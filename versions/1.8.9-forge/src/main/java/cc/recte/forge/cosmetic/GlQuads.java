package cc.recte.forge.cosmetic;

import cc.recte.module.impl.cosmetic.CosmeticBlend;
import cc.recte.module.impl.cosmetic.EyeSpace;
import cc.recte.module.impl.cosmetic.QuadSink;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

import java.nio.FloatBuffer;
import java.util.function.Consumer;

/**
 * Draws cosmetic quads with the current OpenGL matrix from inside a player render layer: unlit, full bright and
 * depth tested, restoring the entity render state afterwards.
 */
final class GlQuads {
    private static final FloatBuffer MATRIX = GLAllocation.createDirectFloatBuffer(16);
    /** State saved by begin for end; layers draw one batch at a time on the render thread. */
    private static boolean lighting;
    private static int shadeModel;

    private GlQuads() {
    }

    /** Untextured geometry, both faces. Only solid geometry writes depth, so overlapping layers all show. */
    static void draw(CosmeticBlend blend, Consumer<QuadSink> geometry) {
        GlStateManager.disableTexture2D();
        begin(blend != CosmeticBlend.SOLID);
        if (blend != CosmeticBlend.SOLID) {
            // Blend functions go through the separate setter only, so GlStateManager's cache matches GL afterwards.
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA,
                    blend == CosmeticBlend.ADDITIVE ? GL11.GL_ONE : GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE,
                    GL11.GL_ONE_MINUS_SRC_ALPHA);
            GlStateManager.depthMask(false);
        }
        WorldRenderer buffer = Tessellator.getInstance().getWorldRenderer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        geometry.accept((x, y, z, u, v, argb) -> buffer.pos(x, y, z)
                .color(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, argb >>> 24).endVertex());
        Tessellator.getInstance().draw();
        end();
        GlStateManager.enableTexture2D();
    }

    /** Opaque textured geometry with its lighting baked into the vertex colors; back faces are culled. */
    static void drawTextured(ResourceLocation texture, Consumer<QuadSink> geometry) {
        Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
        begin(false);
        GlStateManager.enableCull();
        WorldRenderer buffer = Tessellator.getInstance().getWorldRenderer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
        geometry.accept((x, y, z, u, v, argb) -> buffer.pos(x, y, z).tex(u, v)
                .color(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, argb >>> 24).endVertex());
        Tessellator.getInstance().draw();
        // Living entities render their layers with culling off.
        GlStateManager.disableCull();
        end();
    }

    /** Blended sprites cut from a texture atlas, both faces, writing no depth. */
    static void drawSprites(ResourceLocation atlas, CosmeticBlend blend, Consumer<QuadSink> geometry) {
        Minecraft.getMinecraft().getTextureManager().bindTexture(atlas);
        begin(true);
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA,
                blend == CosmeticBlend.ADDITIVE ? GL11.GL_ONE : GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE,
                GL11.GL_ONE_MINUS_SRC_ALPHA);
        GlStateManager.depthMask(false);
        WorldRenderer buffer = Tessellator.getInstance().getWorldRenderer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
        geometry.accept((x, y, z, u, v, argb) -> buffer.pos(x, y, z).tex(u, v)
                .color(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, argb >>> 24).endVertex());
        Tessellator.getInstance().draw();
        end();
    }

    /** The camera's right and up axes in world space, read from a world pass whose model-view only turns. */
    static void cameraAxes(float[] right, float[] up) {
        float[] modelView = read(GL11.GL_MODELVIEW_MATRIX);
        right[0] = modelView[0];
        right[1] = modelView[4];
        right[2] = modelView[8];
        up[0] = modelView[1];
        up[1] = modelView[5];
        up[2] = modelView[9];
    }

    /**
     * Projects a camera-relative point with the current matrices into normalized device coordinates (-1..1, +y up);
     * false when it lies outside the view.
     */
    static boolean project(float x, float y, float z, float[] ndc) {
        float[] m = read(GL11.GL_MODELVIEW_MATRIX);
        float[] p = read(GL11.GL_PROJECTION_MATRIX);
        float ex = m[0] * x + m[4] * y + m[8] * z + m[12];
        float ey = m[1] * x + m[5] * y + m[9] * z + m[13];
        float ez = m[2] * x + m[6] * y + m[10] * z + m[14];
        float ew = m[3] * x + m[7] * y + m[11] * z + m[15];
        float cx = p[0] * ex + p[4] * ey + p[8] * ez + p[12] * ew;
        float cy = p[1] * ex + p[5] * ey + p[9] * ez + p[13] * ew;
        float cz = p[2] * ex + p[6] * ey + p[10] * ez + p[14] * ew;
        float cw = p[3] * ex + p[7] * ey + p[11] * ez + p[15] * ew;
        if (cw <= 1e-4f || Math.abs(cx) > cw || Math.abs(cy) > cw || Math.abs(cz) > cw) {
            return false;
        }
        ndc[0] = cx / cw;
        ndc[1] = cy / cw;
        return true;
    }

    private static void begin(boolean blended) {
        lighting = GL11.glIsEnabled(GL11.GL_LIGHTING);
        shadeModel = GL11.glGetInteger(GL11.GL_SHADE_MODEL);
        GlStateManager.disableLighting();
        GlStateManager.disableAlpha();
        if (blended) {
            GlStateManager.enableBlend();
        } else {
            GlStateManager.disableBlend();
        }
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
        GlStateManager.disableTexture2D();
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
    }

    private static void end() {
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
