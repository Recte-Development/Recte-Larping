package cc.recte.forge.platform;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;

/**
 * Draws screens and the HUD on the client thread from vertex arrays, as vanilla's Tessellator does but without its
 * per-vertex format handling, which cost more than everything else in a menu frame. Each batch leaves GL state the
 * way vanilla's {@code Gui.drawRect} does: texturing and alpha test on, blending off, plus a white current color.
 */
public final class GuiRenderer extends GlRenderer {
    /** Bytes per vertex: x and y floats, then RGBA bytes; textured vertices put u and v floats before the color. */
    private static final int COLORED_STRIDE = 12;
    private static final int TEXTURED_STRIDE = 20;
    private static final boolean LITTLE_ENDIAN = ByteOrder.nativeOrder() == ByteOrder.LITTLE_ENDIAN;
    private final FloatBuffer matrix = BufferUtils.createFloatBuffer(16);
    private ByteBuffer vertices = BufferUtils.createByteBuffer(1 << 20);
    private IntBuffer words = vertices.asIntBuffer();
    private int vertexCount;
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
        words.clear();
        vertexCount = 0;
    }

    @Override
    protected void beginTextured(int texture) {
        this.texture = texture;
        words.clear();
        vertexCount = 0;
    }

    @Override
    protected void vertex(float x, float y, int argb) {
        reserve(COLORED_STRIDE / 4);
        words.put(Float.floatToRawIntBits(x));
        words.put(Float.floatToRawIntBits(y));
        words.put(rgba(argb));
        vertexCount++;
    }

    @Override
    protected void vertex(float x, float y, float u, float v, int argb) {
        reserve(TEXTURED_STRIDE / 4);
        words.put(Float.floatToRawIntBits(x));
        words.put(Float.floatToRawIntBits(y));
        words.put(Float.floatToRawIntBits(u));
        words.put(Float.floatToRawIntBits(v));
        words.put(rgba(argb));
        vertexCount++;
    }

    /** The alpha test would cut off the faint edge pixels of anti-aliased shapes and text. */
    @Override
    protected void endBatch() {
        GlStateManager.enableBlend();
        GlStateManager.disableAlpha();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        int stride = texture == 0 ? COLORED_STRIDE : TEXTURED_STRIDE;
        vertices.clear();
        GL11.glVertexPointer(2, GL11.GL_FLOAT, stride, vertices);
        GL11.glEnableClientState(GL11.GL_VERTEX_ARRAY);
        vertices.position(stride - 4);
        GL11.glColorPointer(4, GL11.GL_UNSIGNED_BYTE, stride, vertices);
        GL11.glEnableClientState(GL11.GL_COLOR_ARRAY);
        if (texture == 0) {
            GlStateManager.disableTexture2D();
        } else {
            GlStateManager.enableTexture2D();
            GlStateManager.bindTexture(texture);
            vertices.position(8);
            OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit);
            GL11.glTexCoordPointer(2, GL11.GL_FLOAT, stride, vertices);
            GL11.glEnableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
        }
        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, vertexCount);
        GL11.glDisableClientState(GL11.GL_VERTEX_ARRAY);
        GL11.glDisableClientState(GL11.GL_COLOR_ARRAY);
        if (texture != 0) {
            GL11.glDisableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
        }
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        GlStateManager.enableAlpha();
        // The color array leaves GL's current color undefined, so GlStateManager's cache must not skip resetting it.
        GlStateManager.resetColor();
        GlStateManager.color(1, 1, 1, 1);
    }

    @Override
    protected void bindTexture(int texture) {
        GlStateManager.bindTexture(texture);
    }

    /** The font renderer would draw alpha under 4 opaque, as it reads such colors as having no alpha at all. */
    @Override
    protected void gameText(String text, float x, float y, int argb, boolean shadow) {
        if (argb >>> 24 < 4) {
            return;
        }
        flush();
        GlStateManager.pushMatrix();
        transformMatrix(matrix);
        GlStateManager.multMatrix(matrix);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        Minecraft.getMinecraft().fontRendererObj.drawString(text, x, y, argb, shadow);
        GlStateManager.popMatrix();
        GlStateManager.disableBlend();
        GlStateManager.color(1, 1, 1, 1);
    }

    private void reserve(int count) {
        if (words.remaining() >= count) {
            return;
        }
        ByteBuffer larger = BufferUtils.createByteBuffer(vertices.capacity() * 2);
        IntBuffer largerWords = larger.asIntBuffer();
        words.flip();
        largerWords.put(words);
        vertices = larger;
        words = largerWords;
    }

    /** GL reads the color as R, G, B and A bytes, in that order in memory. */
    private static int rgba(int argb) {
        return LITTLE_ENDIAN ? argb & 0xFF00FF00 | argb >> 16 & 0xFF | (argb & 0xFF) << 16 : argb << 8 | argb >>> 24;
    }
}
