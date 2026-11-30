package cc.recte.forge.cosmetic;

import cc.recte.Recte;
import cc.recte.module.impl.Hats;
import cc.recte.module.impl.cosmetic.CosmeticBlend;
import cc.recte.module.impl.cosmetic.HatsFrame;
import cc.recte.module.impl.cosmetic.HornFire;
import cc.recte.module.impl.cosmetic.HornStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.BlockPos;
import net.minecraft.util.ResourceLocation;

/**
 * Draws the Hats module's hats on players, attached to the model's head. The horns' fire burns in world space, so
 * it is drawn with the world pass's camera transform; neither it nor the headband's tails move in GUI previews.
 */
public final class CosmeticHatsLayer implements LayerRenderer<AbstractClientPlayer> {
    /** Stands in for the reference's bloom on the inner flames. */
    private static final float GLOW_SPREAD = 1.5f;
    private static final float GLOW_ALPHA = 0.6f * 0.55f;
    private final RenderPlayer renderer;

    public CosmeticHatsLayer(RenderPlayer renderer) {
        this.renderer = renderer;
    }

    /** Whether a hooded hat covers this player's head, so the head is not drawn. */
    public static boolean hidesHead(Entity entity) {
        Minecraft minecraft = Minecraft.getMinecraft();
        return entity instanceof EntityPlayer && minecraft.thePlayer != null && !((EntityPlayer) entity).isSpectator()
                && Recte.modules().get(Hats.class).hidesHead(entity == minecraft.thePlayer,
                entity.getDistanceSqToEntity(minecraft.thePlayer));
    }

    @Override
    public void doRenderLayer(AbstractClientPlayer player, float limbSwing, float limbSwingAmount, float partialTicks,
                              float ageInTicks, float netHeadYaw, float headPitch, float scale) {
        Hats hats = Recte.modules().get(Hats.class);
        Minecraft minecraft = Minecraft.getMinecraft();
        if (!hats.isEnabled() || minecraft.thePlayer == null || !player.isEntityAlive() || player.isInvisible()
                || CharacterView.replaces(player)
                || player.isSpectator() || player.isPlayerSleeping()
                || !hats.wears(player == minecraft.thePlayer, player.getDistanceSqToEntity(minecraft.thePlayer))) {
            return;
        }
        int light = player.worldObj.getLightFromNeighbors(
                new BlockPos(player.posX, player.posY + player.getEyeHeight(), player.posZ));
        HatsFrame frame = hats.frame(partialTicks, light, player.getEntityId());
        RenderManager renderManager = minecraft.getRenderManager();
        double seconds = hats.seconds(partialTicks);
        float[] view = CosmeticWorldPass.view();

        GlStateManager.pushMatrix();
        if (player.isSneaking()) {
            // The model shifts itself down while sneaking; layers repeat that before following a part.
            GlStateManager.translate(0, 0.2F, 0);
        }
        ModelParts.follow(renderer.getMainModel().bipedHead, scale);
        float[] viewer = GlQuads.viewer();
        boolean preview = GlQuads.isOrthographic() || view == null;
        double[] head = preview ? null : GlQuads.toWorld(view, GlQuads.modelView());
        if (head != null && frame.wearsHeadband()) {
            hats.tails(player.getEntityId()).update(seconds, head, renderManager.viewerPosX,
                    renderManager.viewerPosY, renderManager.viewerPosZ, 0, -1, 0, hats.tailLength());
        }
        for (HatsFrame.Textured part : frame.textured()) {
            ResourceLocation texture = HatTextures.location(hats, part);
            if (texture == null) {
                continue;
            }
            if (part.additive) {
                GlQuads.drawSprites(texture, CosmeticBlend.ADDITIVE, part::emit);
            } else {
                GlQuads.drawTextured(texture, part::emit);
            }
        }
        for (CosmeticBlend blend : CosmeticBlend.values()) {
            if (frame.has(blend)) {
                GlQuads.draw(blend, sink -> frame.emit(blend, sink, viewer));
            }
        }
        GlStateManager.popMatrix();

        HornStyle style = hats.hornStyle();
        float centerZ = hats.hornsCenterZ();
        ResourceLocation fireTexture = head == null || style == null || Float.isNaN(centerZ) ? null
                : HatTextures.imported(hats, HornStyle.FIRE_TEXTURE_PATH);
        if (fireTexture == null) {
            return;
        }
        float size = hats.hornSize(style);
        double z = centerZ * size;
        double emitterX = head[1] * -0.5 + head[2] * z + head[3];
        double emitterY = head[5] * -0.5 + head[6] * z + head[7];
        double emitterZ = head[9] * -0.5 + head[10] * z + head[11];
        HornFire fire = hats.fire(player.getEntityId());
        fire.update(seconds, renderManager.viewerPosX + emitterX, renderManager.viewerPosY + emitterY + 0.24 * size,
                renderManager.viewerPosZ + emitterZ, size * hats.fireSize(), hats.fireHeat());
        int[] colors = hats.hornColors(style);
        int ember = style.emberColor();
        float[] right = {view[0], view[4], view[8]};
        float[] up = {view[1], view[5], view[9]};
        double cameraX = renderManager.viewerPosX;
        double cameraY = renderManager.viewerPosY;
        double cameraZ = renderManager.viewerPosZ;
        GlStateManager.pushMatrix();
        GlQuads.loadModelView(view);
        GlQuads.drawSprites(fireTexture, CosmeticBlend.TRANSLUCENT, sink -> fire.emit(sink, false, colors[1], colors[2],
                ember, 1, 1, cameraX, cameraY, cameraZ, right, up));
        GlQuads.drawSprites(fireTexture, CosmeticBlend.ADDITIVE, sink -> {
            fire.emit(sink, true, colors[1], colors[2], ember, 1, 1, cameraX, cameraY, cameraZ, right, up);
            fire.emit(sink, true, colors[1], colors[2], ember, GLOW_ALPHA, GLOW_SPREAD, cameraX, cameraY, cameraZ,
                    right, up);
        });
        GlStateManager.popMatrix();
    }

    @Override
    public boolean shouldCombineTextures() {
        return false;
    }
}
