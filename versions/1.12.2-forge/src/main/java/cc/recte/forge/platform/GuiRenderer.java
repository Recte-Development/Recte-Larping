package cc.recte.forge.platform;

import cc.recte.platform.Texture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;

/**
 * Draws screens and the HUD on the client thread through a Tessellator. Each batch leaves GL state the way
 * vanilla's {@code Gui.drawRect} does: texturing and alpha test on, blending off, plus a white current color.
 */
public final class GuiRenderer extends GlRenderer {
    // Its own Tessellator, since a batch stays open across Renderer calls while vanilla code may draw in between.
    private final Tessellator tessellator = new Tessellator(0x200000);
    private final BufferBuilder buffer = tessellator.getBuffer();
    /** The open batch's texture, 0 for a colored batch. Bound only when the batch is drawn. */
    private int texture;

    /** Starts a frame in the GUI coordinates of the scale factor, drawn into Minecraft's framebuffer. */
    public void beginFrame(int scaleFactor) {
        startFrame(scaleFactor, Minecraft.getMinecraft().displayHeight);
    }

    public void endFrame() {
        finishFrame();
    }

    @Override
    protected void beginColored() {
        texture = 0;
        buffer.begin(GL11.GL_TRIANGLES, DefaultVertexFormats.POSITION_COLOR);
    }

    @Override
    protected void beginTextured(int texture) {
        this.texture = texture;
        buffer.begin(GL11.GL_TRIANGLES, DefaultVertexFormats.POSITION_TEX_COLOR);
    }

    @Override
    protected void vertex(float x, float y, int argb) {
        buffer.pos(x, y, 0).color(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, argb >>> 24).endVertex();
    }

    @Override
    protected void vertex(float x, float y, float u, float v, int argb) {
        buffer.pos(x, y, 0).tex(u, v).color(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, argb >>> 24)
                .endVertex();
    }

    /** The alpha test would cut off the faint edge pixels of anti-aliased shapes and text. */
    @Override
    protected void endBatch() {
        GlStateManager.enableBlend();
        GlStateManager.disableAlpha();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE,
                GlStateManager.DestFactor.ZERO);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        if (texture == 0) {
            GlStateManager.disableTexture2D();
        } else {
            GlStateManager.enableTexture2D();
            GlStateManager.bindTexture(texture);
        }
        tessellator.draw();
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        GlStateManager.enableAlpha();
        // The color array leaves GL's current color undefined.
        GlStateManager.color(1, 1, 1, 1);
    }

    @Override
    protected void bindTexture(int texture) {
        GlStateManager.bindTexture(texture);
    }

    @Override
    protected int textureId(Texture texture) {
        return ((TextureAsset) texture).getGlTextureId();
    }
}
