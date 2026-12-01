package cc.recte.forge.cosmetic;

import cc.recte.Recte;
import cc.recte.module.impl.HeadlessKorblox;
import cc.recte.module.impl.cosmetic.KorbloxLeg;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/** Draws the Korblox bone spike in place of the chosen leg, and decides which head and leg parts a player hides. */
public final class CosmeticKorbloxLayer implements LayerRenderer<AbstractClientPlayer> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(Recte.MOD_ID, "dynamic/korblox_leg");
    private static boolean textureLoaded;
    private final RenderPlayer renderer;

    public CosmeticKorbloxLayer(RenderPlayer renderer) {
        this.renderer = renderer;
    }

    /** How much of this player's head to hide, as a {@link HeadlessKorblox} level. */
    public static int headLevel(AbstractClientPlayer player) {
        return korblox().headLevel(player == Minecraft.getMinecraft().thePlayer, player.isSpectator());
    }

    public static boolean spikesRightLeg(AbstractClientPlayer player) {
        return korblox().spikesRightLeg(player == Minecraft.getMinecraft().thePlayer, player.isSpectator());
    }

    public static boolean spikesLeftLeg(AbstractClientPlayer player) {
        return korblox().spikesLeftLeg(player == Minecraft.getMinecraft().thePlayer, player.isSpectator());
    }

    @Override
    public void doRenderLayer(AbstractClientPlayer player, float limbSwing, float limbSwingAmount, float partialTicks,
                              float ageInTicks, float netHeadYaw, float headPitch, float scale) {
        boolean right = spikesRightLeg(player);
        boolean left = spikesLeftLeg(player);
        if (player.isInvisible() || CharacterView.replaces(player) || !right && !left) {
            return;
        }
        if (!textureLoaded) {
            DynamicTexture texture = new DynamicTexture(KorbloxLeg.TEXTURE_SIZE, KorbloxLeg.TEXTURE_SIZE);
            int[] pixels = KorbloxLeg.texture();
            System.arraycopy(pixels, 0, texture.getTextureData(), 0, pixels.length);
            texture.updateDynamicTexture();
            Minecraft.getMinecraft().getTextureManager().loadTexture(TEXTURE, texture);
            textureLoaded = true;
        }
        Minecraft.getMinecraft().getTextureManager().bindTexture(TEXTURE);
        GlStateManager.color(1, 1, 1, 1);
        // Living entities render their layers with culling off; the spike is closed and wound outward.
        GlStateManager.enableCull();
        drawLegs(player, right, left, scale, false);
        if (korblox().glows()) {
            // Light added over the lit bone; it ignores world light, so the point glows in the dark.
            GlStateManager.disableLighting();
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE, GL11.GL_ONE, GL11.GL_ZERO);
            GlStateManager.depthMask(false);
            GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
            GlStateManager.disableTexture2D();
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            drawLegs(player, right, left, scale, true);
            GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
            GlStateManager.enableTexture2D();
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GlStateManager.depthMask(true);
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE,
                    GL11.GL_ZERO);
            GlStateManager.disableBlend();
            GlStateManager.enableLighting();
        }
        GlStateManager.disableCull();
    }

    /** True: the base pass takes the red hurt tint like the body. */
    @Override
    public boolean shouldCombineTextures() {
        return true;
    }

    private void drawLegs(AbstractClientPlayer player, boolean right, boolean left, float scale, boolean glow) {
        if (right) {
            drawLeg(player, renderer.getMainModel().bipedRightLeg, false, scale, glow);
        }
        if (left) {
            drawLeg(player, renderer.getMainModel().bipedLeftLeg, true, scale, glow);
        }
    }

    private static void drawLeg(AbstractClientPlayer player, ModelRenderer leg, boolean leftLeg, float scale,
                                boolean glow) {
        GlStateManager.pushMatrix();
        if (player.isSneaking()) {
            // The model shifts itself down while sneaking; layers repeat that before following a part.
            GlStateManager.translate(0, 0.2F, 0);
        }
        ModelParts.follow(leg, scale);
        WorldRenderer buffer = Tessellator.getInstance().getWorldRenderer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR_NORMAL);
        korblox().emitSpike((x, y, z, u, v, argb, nx, ny, nz) -> buffer.pos(x, y, z).tex(u, v)
                .color(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, argb >>> 24).normal(nx, ny, nz).endVertex(),
                leftLeg, glow);
        Tessellator.getInstance().draw();
        GlStateManager.popMatrix();
    }

    private static HeadlessKorblox korblox() {
        return Recte.modules().get(HeadlessKorblox.class);
    }
}
