package cc.recte.fabric.cosmetic;

import cc.recte.Recte;
import cc.recte.module.impl.Hats;
import cc.recte.module.impl.cosmetic.CosmeticBlend;
import cc.recte.module.impl.cosmetic.HatsFrame;
import cc.recte.module.impl.cosmetic.HornFire;
import cc.recte.module.impl.cosmetic.HornStyle;
import cc.recte.module.impl.cosmetic.QuadSink;
import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * Draws the Hats module's hats on players, attached to the model's head part. The horns' fire burns in world space,
 * so it is drawn without the head's pose; neither it nor the headband's tails move in GUI previews.
 */
public final class CosmeticHatsLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    /** Stands in for the reference's bloom on the inner flames. */
    private static final float GLOW_SPREAD = 1.5f;
    private static final float GLOW_ALPHA = 0.6f * 0.55f;
    private static RenderType fireOuter;
    private static RenderType fireInner;

    public CosmeticHatsLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    /** Whether a hooded hat covers this player's head, so the head is not drawn. */
    public static boolean hidesHead(Entity entity) {
        Minecraft minecraft = Minecraft.getInstance();
        return entity instanceof Player && minecraft.player != null && !entity.isSpectator()
                && Recte.modules().get(Hats.class).hidesHead(entity == minecraft.player,
                entity.distanceToSqr(minecraft.player));
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state,
                       float yRot, float xRot) {
        Hats hats = Recte.modules().get(Hats.class);
        Minecraft minecraft = Minecraft.getInstance();
        if (!hats.isEnabled() || state.isInvisible || minecraft.level == null || minecraft.player == null
                || !(minecraft.level.getEntity(state.id) instanceof AbstractClientPlayer player)) {
            return;
        }
        if (!player.isAlive() || player.isInvisible() || player.isSpectator() || player.isSwimming()
                || player.isFallFlying() || player.isVisuallyCrawling() || player.isSleeping()
                || !hats.wears(player == minecraft.player, player.distanceToSqr(minecraft.player))) {
            return;
        }
        float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        int eyeLight = minecraft.level.getMaxLocalRawBrightness(BlockPos.containing(player.getEyePosition(partialTick)));
        HatsFrame frame = hats.frame(partialTick, eyeLight, player.getId());
        boolean preview = RenderSystem.getProjectionType() == ProjectionType.ORTHOGRAPHIC;
        Camera camera = minecraft.gameRenderer.getMainCamera();
        Vec3 cameraPosition = camera.position();
        double seconds = hats.seconds(partialTick);

        poseStack.pushPose();
        getParentModel().head.translateAndRotate(poseStack);
        Matrix4f head = new Matrix4f(poseStack.last().pose());
        if (!preview && frame.wearsHeadband()) {
            hats.tails(player.getId()).update(seconds, rows(head), cameraPosition.x, cameraPosition.y,
                    cameraPosition.z, 0, -1, 0, hats.tailLength());
        }
        for (HatsFrame.Textured part : frame.textured()) {
            RenderType type = HatTextures.type(hats, part);
            if (type != null) {
                collector.order(part.additive ? 3 : 0).submitCustomGeometry(poseStack, type,
                        (pose, consumer) -> part.emit(textured(pose, consumer)));
            }
        }
        for (CosmeticBlend blend : CosmeticBlend.values()) {
            if (frame.has(blend)) {
                collector.order(CosmeticRenderTypes.order(blend)).submitCustomGeometry(poseStack,
                        CosmeticRenderTypes.of(blend), (pose, consumer) -> frame.emit(blend,
                                (x, y, z, u, v, argb) -> consumer.addVertex(pose, x, y, z).setColor(argb),
                                CosmeticRenderTypes.cameraIn(pose)));
            }
        }
        poseStack.popPose();

        HornStyle style = hats.hornStyle();
        float centerZ = hats.hornsCenterZ();
        Identifier fireTexture = style == null || preview || Float.isNaN(centerZ) ? null
                : HatTextures.imported(hats, HornStyle.FIRE_TEXTURE_PATH);
        if (fireTexture == null) {
            return;
        }
        if (fireOuter == null) {
            fireOuter = CosmeticRenderTypes.sprites("horn_fire_outer", fireTexture, CosmeticBlend.TRANSLUCENT);
            fireInner = CosmeticRenderTypes.sprites("horn_fire_inner", fireTexture, CosmeticBlend.ADDITIVE);
        }
        float size = hats.hornSize(style);
        Vector3f emitter = head.transformPosition(0, -0.5f, centerZ * size, new Vector3f());
        HornFire fire = hats.fire(player.getId());
        fire.update(seconds, cameraPosition.x + emitter.x, cameraPosition.y + emitter.y + 0.24 * size,
                cameraPosition.z + emitter.z, size * hats.fireSize(), hats.fireHeat());
        int[] colors = hats.hornColors(style);
        int ember = style.emberColor();
        Vector3fc left = camera.leftVector();
        Vector3fc up = camera.upVector();
        float[] right = {-left.x(), -left.y(), -left.z()};
        float[] upward = {up.x(), up.y(), up.z()};
        PoseStack world = new PoseStack();
        collector.order(2).submitCustomGeometry(world, fireOuter, (pose, consumer) -> fire.emit(
                textured(pose, consumer), false, colors[1], colors[2], ember, 1, 1, cameraPosition.x,
                cameraPosition.y, cameraPosition.z, right, upward));
        collector.order(3).submitCustomGeometry(world, fireInner, (pose, consumer) -> {
            QuadSink sink = textured(pose, consumer);
            fire.emit(sink, true, colors[1], colors[2], ember, 1, 1, cameraPosition.x, cameraPosition.y,
                    cameraPosition.z, right, upward);
            fire.emit(sink, true, colors[1], colors[2], ember, GLOW_ALPHA, GLOW_SPREAD, cameraPosition.x,
                    cameraPosition.y, cameraPosition.z, right, upward);
        });
    }

    private static QuadSink textured(PoseStack.Pose pose, VertexConsumer consumer) {
        return (x, y, z, u, v, argb) -> consumer.addVertex(pose, x, y, z).setUv(u, v).setColor(argb);
    }

    /** The pose as a row-major 3x4 matrix: head-part space to camera-relative world space. */
    private static double[] rows(Matrix4f m) {
        return new double[] {m.m00(), m.m10(), m.m20(), m.m30(), m.m01(), m.m11(), m.m21(), m.m31(),
                m.m02(), m.m12(), m.m22(), m.m32()};
    }
}
