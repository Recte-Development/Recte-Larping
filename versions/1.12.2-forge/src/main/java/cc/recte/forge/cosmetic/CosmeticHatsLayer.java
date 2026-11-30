package cc.recte.forge.cosmetic;

import cc.recte.Recte;
import cc.recte.module.impl.Hats;
import cc.recte.module.impl.cosmetic.CosmeticBlend;
import cc.recte.module.impl.cosmetic.HatsFrame;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;

/** Draws the Hats module's hats on players, attached to the model's head. */
public final class CosmeticHatsLayer implements LayerRenderer<AbstractClientPlayer> {
    private static final ResourceLocation SHAKESPEARE = new ResourceLocation(Recte.MOD_ID, Hats.SHAKESPEARE_TEXTURE);
    private final RenderPlayer renderer;

    public CosmeticHatsLayer(RenderPlayer renderer) {
        this.renderer = renderer;
    }

    @Override
    public void doRenderLayer(AbstractClientPlayer player, float limbSwing, float limbSwingAmount, float partialTicks,
                              float ageInTicks, float netHeadYaw, float headPitch, float scale) {
        Hats hats = Recte.modules().get(Hats.class);
        Minecraft minecraft = Minecraft.getMinecraft();
        if (!hats.isEnabled() || minecraft.player == null || !player.isEntityAlive() || player.isInvisible()
                || player.isSpectator() || player.isPlayerSleeping() || player.isElytraFlying()
                || !hats.wears(player == minecraft.player, player.getDistanceSq(minecraft.player))) {
            return;
        }
        int light = player.world.getLightFromNeighbors(
                new BlockPos(player.posX, player.posY + player.getEyeHeight(), player.posZ));
        HatsFrame frame = hats.frame(partialTicks, light);

        GlStateManager.pushMatrix();
        if (player.isSneaking()) {
            // The model shifts itself down while sneaking; layers repeat that before following a part.
            GlStateManager.translate(0, 0.2F, 0);
        }
        ModelParts.follow(renderer.getMainModel().bipedHead, scale);
        float[] viewer = GlQuads.viewer();
        if (frame.hasTextured()) {
            GlQuads.drawTextured(SHAKESPEARE, frame::emitTextured);
        }
        for (CosmeticBlend blend : CosmeticBlend.values()) {
            if (frame.has(blend)) {
                GlQuads.draw(blend, sink -> frame.emit(blend, sink, viewer));
            }
        }
        GlStateManager.popMatrix();
    }

    @Override
    public boolean shouldCombineTextures() {
        return false;
    }
}
