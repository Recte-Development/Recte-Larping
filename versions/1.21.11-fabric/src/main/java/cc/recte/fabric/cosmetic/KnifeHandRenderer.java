package cc.recte.fabric.cosmetic;

import cc.recte.Recte;
import cc.recte.module.impl.SwordSkins;
import cc.recte.module.impl.cosmetic.HeldItem;
import cc.recte.module.impl.cosmetic.KnifeFrame;
import cc.recte.module.impl.cosmetic.KnifeView;
import cc.recte.module.impl.cosmetic.LitQuadSink;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwingAnimationType;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;

/** Draws Sword Skins in the first-person hand pass, in place of vanilla's arm and held sword. */
public final class KnifeHandRenderer {
    /** The finish is lit at least this bright in block light, so the blade's colors show in the dark. */
    private static final int MIN_FINISH_BLOCK_LIGHT = 11;
    private static final KnifeView VIEW = new KnifeView();
    private static final Matrix4f MATRIX = new Matrix4f();
    private static final Map<String, Identifier> TEXTURES = new HashMap<>();

    private KnifeHandRenderer() {
    }

    /**
     * Submits the hand's sword skin; false when vanilla should draw the hand. The arguments are those vanilla's
     * renderArmWithItem gets: the stack it draws, which lags the inventory while the swap animation plays.
     */
    public static boolean render(AbstractClientPlayer player, InteractionHand hand, float attack, ItemStack stack,
                                 float equip, float partialTick, PoseStack poseStack, SubmitNodeCollector collector,
                                 int light) {
        Minecraft minecraft = Minecraft.getInstance();
        if (player != minecraft.player || player.isScoping()) {
            return false;
        }
        SwordSkins skins = Recte.modules().get(SwordSkins.class);
        if (!skins.isEnabled()) {
            return false;
        }
        HeldItem drawn = FabricKnifeGame.describe(stack);
        if (!drawn.isSword()) {
            return false;
        }
        HumanoidArm arm = hand == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
        KnifeView view = VIEW;
        view.offhand = hand == InteractionHand.OFF_HAND;
        view.side = arm == HumanoidArm.RIGHT ? 1 : -1;
        view.slimArms = player.getSkin().model() == PlayerModelType.SLIM;
        view.drawn = drawn;
        view.held = FabricKnifeGame.describe(player.getItemInHand(hand));
        view.attack = attack;
        view.equip = equip;
        view.partialTick = partialTick;
        view.invisible = player.isInvisible();
        view.usingItem = player.isUsingItem();
        view.usingThisHand = player.isUsingItem() && player.getUsedItemHand() == hand;
        view.riptide = player.isAutoSpinAttack();
        view.whacks = stack.getSwingAnimation().type() == SwingAnimationType.WHACK;
        view.windowFocused = minecraft.isWindowActive();
        view.swinging = player.swinging && player.swingingArm == hand;
        view.swingIndex = player.swingTime;
        view.walkPosition = player.walkAnimation.position(partialTick);
        view.walkSpeed = player.walkAnimation.speed(partialTick);
        view.grounded = player.onGround() && !player.isPassenger() && !player.isInWater();
        view.foil = stack.hasFoil();
        view.player = player;
        view.level = player.level();
        KnifeFrame frame = skins.firstPerson(view);
        if (frame == null) {
            return false;
        }
        submit(frame, player, arm, poseStack, collector, light);
        return true;
    }

    private static void submit(KnifeFrame frame, AbstractClientPlayer player, HumanoidArm arm, PoseStack poseStack,
                               SubmitNodeCollector collector, int light) {
        float[] armTransform = frame.arm();
        if (armTransform != null) {
            poseStack.pushPose();
            poseStack.mulPose(MATRIX.set(armTransform));
            AvatarRenderer<AbstractClientPlayer> renderer =
                    Minecraft.getInstance().getEntityRenderDispatcher().getPlayerRenderer(player);
            Identifier skin = player.getSkin().body().texturePath();
            if (arm == HumanoidArm.RIGHT) {
                renderer.renderRightHand(poseStack, collector, light, skin,
                        player.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE));
            } else {
                renderer.renderLeftHand(poseStack, collector, light, skin,
                        player.isModelPartShown(PlayerModelPart.LEFT_SLEEVE));
            }
            poseStack.popPose();
        }
        Identifier texture = texture(frame.texture());
        int finishLight = LightTexture.pack(Math.max(LightTexture.block(light), MIN_FINISH_BLOCK_LIGHT),
                LightTexture.sky(light));
        for (int i = 0; i < frame.parts(); i++) {
            int part = i;
            poseStack.pushPose();
            poseStack.mulPose(MATRIX.set(frame.part(i)));
            if (frame.isSilicone()) {
                collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(texture), (pose, consumer) ->
                        frame.emitSilicone(part, CosmeticRenderTypes.cameraIn(pose), sink(pose, consumer, light)));
            } else if (frame.isFinished(i)) {
                collector.submitCustomGeometry(poseStack, RenderTypes.entitySolid(texture(KnifeFrame.layerTexture(0))),
                        (pose, consumer) -> frame.emitLayer(part, 0, sink(pose, consumer, finishLight)));
                for (int layer = 1; layer <= 2; layer++) {
                    int shown = layer;
                    collector.order(1).submitCustomGeometry(poseStack,
                            RenderTypes.eyes(texture(KnifeFrame.layerTexture(layer))),
                            (pose, consumer) -> frame.emitLayer(part, shown, sink(pose, consumer, finishLight)));
                }
            } else {
                collector.submitCustomGeometry(poseStack, RenderTypes.entitySolid(texture),
                        (pose, consumer) -> frame.emit(part, sink(pose, consumer, light)));
            }
            if (frame.glint()) {
                // After the finish layers on knives; the glint tests for equal depth, so it lands on the part itself.
                collector.order(frame.model().isKnife() ? 2 : 1).submitCustomGeometry(poseStack, RenderTypes.glint(),
                        (pose, consumer) -> frame.emitGlint(part,
                                (x, y, z, u, v, argb, nx, ny, nz) -> consumer.addVertex(pose, x, y, z).setUv(u, v)));
            }
            poseStack.popPose();
        }
    }

    private static LitQuadSink sink(PoseStack.Pose pose, VertexConsumer consumer, int light) {
        return (x, y, z, u, v, argb, nx, ny, nz) -> consumer.addVertex(pose, x, y, z).setColor(argb).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }

    private static Identifier texture(String name) {
        return TEXTURES.computeIfAbsent(name, path -> Identifier.fromNamespaceAndPath(Recte.MOD_ID, path));
    }
}
