package cc.recte.fabric.cosmetic;

import cc.recte.Recte;
import cc.recte.module.impl.Hats;
import cc.recte.module.impl.cosmetic.CosmeticBlend;
import cc.recte.module.impl.cosmetic.HatsFrame;
import com.mojang.blaze3d.vertex.PoseStack;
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

/** Draws the Hats module's hats on players, attached to the model's head part. */
public final class CosmeticHatsLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final RenderType SHAKESPEARE = CosmeticRenderTypes.textured("shakespeare",
            Identifier.fromNamespaceAndPath(Recte.MOD_ID, Hats.SHAKESPEARE_TEXTURE));

    public CosmeticHatsLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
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
        HatsFrame frame = hats.frame(partialTick, eyeLight);

        poseStack.pushPose();
        getParentModel().head.translateAndRotate(poseStack);
        if (frame.hasTextured()) {
            collector.submitCustomGeometry(poseStack, SHAKESPEARE, (pose, consumer) -> frame.emitTextured(
                    (x, y, z, u, v, argb) -> consumer.addVertex(pose, x, y, z).setUv(u, v).setColor(argb)));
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
    }
}
