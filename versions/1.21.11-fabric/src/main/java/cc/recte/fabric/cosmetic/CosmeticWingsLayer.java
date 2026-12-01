package cc.recte.fabric.cosmetic;

import cc.recte.Recte;
import cc.recte.module.impl.Wings;
import cc.recte.module.impl.cosmetic.Argb;
import cc.recte.module.impl.cosmetic.DragonWings;
import cc.recte.module.impl.cosmetic.LuminousWings;
import cc.recte.module.impl.cosmetic.WingMotion;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.monster.dragon.EnderDragonModel;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Draws the Wings module's wings on players, attached to the model's body part. */
public final class CosmeticWingsLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final Identifier DRAGON_TEXTURE = Identifier.withDefaultNamespace(DragonWings.TEXTURE);
    private static DragonParts dragonParts;

    public CosmeticWingsLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    /** True while this player's wings take the place of the elytra they wear. */
    public static boolean replacesElytra(AvatarRenderState state) {
        AbstractClientPlayer player = wearer(state);
        return player != null && wearsElytra(player);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state,
                       float yRot, float xRot) {
        AbstractClientPlayer player = wearer(state);
        if (player == null) {
            return;
        }
        Wings wings = Recte.modules().get(Wings.class);
        float partialTick = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        double dx = player.getX() - player.xo;
        double dy = player.getY() - player.yo;
        double dz = player.getZ() - player.zo;
        WingMotion motion = wings.motion(state.id);
        motion.update(state.ageInTicks, state.isCrouching, player.walkAnimation.speed(partialTick),
                player.isFallFlying(), player.getFallFlyingTicks() + partialTick,
                !player.onGround() && !player.isPassenger() && !player.onClimbable() && !player.isFallFlying(),
                state.x, state.y, state.z, dy, Math.sqrt(dx * dx + dy * dy + dz * dz), boosted(player));

        poseStack.pushPose();
        getParentModel().body.translateAndRotate(poseStack);
        if (wings.isDragon()) {
            submitDragon(poseStack, collector, light, wings.dragon(motion, state.id, state.isCrouching),
                    wings.dragonColor());
        } else {
            LuminousWings.Frame frame = wings.luminous(motion, partialTick, state.isCrouching);
            // Each pass is its own batch, drawn in order after the entities: halo, membrane, edge, glow.
            submit(collector.order(1), poseStack, frame, LuminousWings.Pass.HALO);
            submit(collector.order(2), poseStack, frame, LuminousWings.Pass.SURFACE);
            submit(collector.order(3), poseStack, frame, LuminousWings.Pass.DETAIL);
            if (frame.glows()) {
                submit(collector.order(4), poseStack, frame, LuminousWings.Pass.GLOW);
            }
        }
        poseStack.popPose();
    }

    private static void submit(OrderedSubmitNodeCollector collector, PoseStack poseStack, LuminousWings.Frame frame,
                               LuminousWings.Pass pass) {
        collector.submitCustomGeometry(poseStack, CosmeticRenderTypes.of(pass.blend()), (pose, consumer) -> {
            float[] camera = CosmeticRenderTypes.cameraIn(pose);
            frame.emit(pass, (x, y, z, u, v, argb) -> consumer.addVertex(pose, x, y, z).setColor(argb),
                    camera[0], camera[1], camera[2]);
        });
    }

    private static void submitDragon(PoseStack poseStack, SubmitNodeCollector collector, int light,
                                     DragonWings.Pose pose, int color) {
        if (dragonParts == null) {
            dragonParts = new DragonParts(EnderDragonModel.createBodyLayer().bakeRoot().getChild("body"));
        }
        DragonParts parts = dragonParts;
        // Both faces, as vanilla draws the dragon: the wing skins are flat, and the left wing is a mirrored copy.
        RenderType type = Argb.alpha(color) == 255
                ? RenderTypes.entityCutoutNoCull(DRAGON_TEXTURE) : RenderTypes.entityTranslucent(DRAGON_TEXTURE);
        for (int side = -1; side <= 1; side += 2) {
            boolean left = side > 0;
            poseStack.pushPose();
            poseStack.translate(side * pose.hingeX, pose.hingeY, pose.hingeZ);
            poseStack.scale(pose.scale, pose.scale, pose.scale);
            // The parts are shared, so they are posed when drawn rather than when submitted.
            collector.submitCustomGeometry(poseStack, type, (stackPose, consumer) -> {
                parts.pose(left, pose);
                PoseStack stack = new PoseStack();
                stack.last().set(stackPose);
                (left ? parts.leftWing : parts.rightWing).render(stack, consumer, light, OverlayTexture.NO_OVERLAY, color);
            });
            poseStack.popPose();
        }
    }

    /** The player wearing wings in this render state, or null if the module draws none on them. */
    private static AbstractClientPlayer wearer(AvatarRenderState state) {
        Wings wings = Recte.modules().get(Wings.class);
        Minecraft minecraft = Minecraft.getInstance();
        if (!wings.isEnabled() || state.isInvisible || minecraft.level == null || minecraft.player == null) {
            return null;
        }
        if (!(minecraft.level.getEntity(state.id) instanceof AbstractClientPlayer player)) {
            return null;
        }
        if (!player.isAlive() || player.isInvisible() || player.isSpectator() || player.isSleeping()
                || player.isInWater() || player.isVisuallyCrawling()) {
            return null;
        }
        boolean self = player == minecraft.player;
        return wings.shows(self, player.getName().getString(), wearsElytra(player), player.distanceToSqr(minecraft.player)) ? player : null;
    }

    private static boolean wearsElytra(AbstractClientPlayer player) {
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        return chest.is(Items.ELYTRA) || chest.has(DataComponents.GLIDER);
    }

    /** A firework is pushing the gliding player: one riding along with them, not one shot from a crossbow. */
    private static boolean boosted(AbstractClientPlayer player) {
        return player.isFallFlying() && !player.level().getEntitiesOfClass(FireworkRocketEntity.class,
                player.getBoundingBox().inflate(1.5), rocket -> rocket.isAlive() && !rocket.isShotAtAngle()).isEmpty();
    }

    /** The vanilla dragon's wings, hinged where the module places them. */
    private static final class DragonParts {
        final ModelPart leftWing;
        final ModelPart rightWing;
        final ModelPart leftTip;
        final ModelPart rightTip;

        DragonParts(ModelPart body) {
            leftWing = body.getChild("left_wing");
            rightWing = body.getChild("right_wing");
            leftTip = leftWing.getChild("left_wing_tip");
            rightTip = rightWing.getChild("right_wing_tip");
            leftWing.setPos(0, 0, 0);
            rightWing.setPos(0, 0, 0);
        }

        void pose(boolean left, DragonWings.Pose pose) {
            if (left) {
                leftWing.setRotation(pose.wingX, pose.wingY, pose.wingZ);
                leftTip.setRotation(0, 0, pose.tipZ);
            } else {
                rightWing.setRotation(pose.wingX, -pose.wingY, -pose.wingZ);
                rightTip.setRotation(0, 0, -pose.tipZ);
            }
        }
    }
}
