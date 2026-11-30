package cc.recte.forge.cosmetic;

import cc.recte.module.impl.cosmetic.EyeSpace;
import cc.recte.module.impl.cosmetic.QuadSink;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;

import java.nio.FloatBuffer;
import java.util.function.Consumer;

/** Draws cosmetic quads with the current OpenGL matrix, from inside a player render layer. */
final class GlQuads {
    private static final FloatBuffer MATRIX = GLAllocation.createDirectFloatBuffer(16);

    private GlQuads() {
    }

    /**
     * Untextured, unlit and full bright: blended over the scene or added to it, depth tested without writing depth,
     * so overlapping cosmetic layers all show. Restores the entity render state afterwards.
     */
    static void drawUnlit(boolean additive, Consumer<QuadSink> geometry) {
        boolean lighting = GL11.glIsEnabled(GL11.GL_LIGHTING);
        int shadeModel = GL11.glGetInteger(GL11.GL_SHADE_MODEL);
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.disableAlpha();
        GlStateManager.enableBlend();
        // Blend functions go through the separate setter only, so GlStateManager's cache matches GL afterwards.
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, additive ? GL11.GL_ONE : GL11.GL_ONE_MINUS_SRC_ALPHA,
                GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GlStateManager.depthMask(false);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
        GlStateManager.disableTexture2D();
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);

        WorldRenderer buffer = Tessellator.getInstance().getWorldRenderer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        geometry.accept((x, y, z, u, v, argb) -> buffer.pos(x, y, z)
                .color(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, argb >>> 24).endVertex());
        Tessellator.getInstance().draw();

        GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
        GlStateManager.enableTexture2D();
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        GlStateManager.shadeModel(shadeModel);
        GlStateManager.depthMask(true);
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GlStateManager.disableBlend();
        GlStateManager.enableAlpha();
        if (lighting) {
            GlStateManager.enableLighting();
        }
        GlStateManager.enableTexture2D();
    }

    /** Where the viewer is in the current model-view frame. */
    static float[] viewer() {
        float[] modelView = read(GL11.GL_MODELVIEW_MATRIX);
        // A perspective projection has -1 in its bottom row's third column; an orthographic one has 0 there.
        boolean orthographic = read(GL11.GL_PROJECTION_MATRIX)[11] == 0;
        return EyeSpace.viewerIn(modelView, orthographic);
    }

    private static float[] read(int matrix) {
        MATRIX.clear();
        GL11.glGetFloat(matrix, MATRIX);
        float[] values = new float[16];
        MATRIX.get(values);
        return values;
    }
}
