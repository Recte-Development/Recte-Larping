package cc.recte.forge.guiworld;

import cc.recte.module.impl.guiworld.Homography;
import cc.recte.module.impl.guiworld.PanelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import java.nio.DoubleBuffer;
import java.nio.FloatBuffer;

/**
 * GUI drawn through a {@link Homography} with the fixed-function pipeline. The homography goes into the projection
 * matrix, so the modelview, and with it item lighting and clip planes, stays in flat GUI pixels while the divide by
 * its depth gives textures and colors their perspective. Clips become GL clip planes in GUI pixels, which follow
 * the perspective where a scissor box could not.
 */
public final class GlWarp implements PanelRenderer.Clipper {
    /** Where the GUI's modelview puts its plane: Minecraft translates GUI drawing 2000 units into the screen. */
    private static final float GUI_DEPTH = -2000f;
    /**
     * Clip depth per GUI unit off that plane, close to the flat projection's 1/1000. A power of two, so the plane
     * itself lands on a depth of exactly 0 wherever the homography puts it.
     */
    private static final float DEPTH_SCALE = 1f / 1024f;
    private static final FloatBuffer MATRIX = BufferUtils.createFloatBuffer(16);
    private static final DoubleBuffer PLANE = BufferUtils.createDoubleBuffer(4);
    private static final int PLANES = 4;

    /**
     * Applies the homography after the GUI projection, until {@link #pop}. Depth leaves the homography out: GUI
     * draws its layers at one depth, each passing the depth test over the last, which needs that depth to come out
     * identical everywhere, and rounding through a tilted homography makes it differ. Drawing nearer or farther than
     * the plane, as items do, keeps its order, at its distance over the homography's depth.
     */
    public static void push(Homography warp) {
        MATRIX.clear();
        GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, MATRIX);
        // Column-major, as GL keeps matrices: the homography acts on x, y and the 1, and passes eye-space z through.
        double[] homography = {
                warp.m00(), warp.m10(), 0, warp.m20(),
                warp.m01(), warp.m11(), 0, warp.m21(),
                0, 0, 1, 0,
                warp.m02(), warp.m12(), 0, warp.m22()};
        float[] combined = new float[16];
        for (int column = 0; column < 4; column++) {
            for (int row = 0; row < 4; row++) {
                double sum = 0;
                for (int k = 0; k < 4; k++) {
                    sum += MATRIX.get(k * 4 + row) * homography[column * 4 + k];
                }
                combined[column * 4 + row] = (float) sum;
            }
        }
        combined[2] = 0;
        combined[6] = 0;
        combined[10] = -DEPTH_SCALE;
        combined[14] = DEPTH_SCALE * GUI_DEPTH;
        MATRIX.clear();
        MATRIX.put(combined).flip();
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.pushMatrix();
        GL11.glLoadMatrix(MATRIX);
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
    }

    public static void pop() {
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.popMatrix();
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
    }

    @Override
    public void clip(float left, float top, float right, float bottom) {
        plane(0, 1, 0, -left);
        plane(1, -1, 0, right);
        plane(2, 0, 1, -top);
        plane(3, 0, -1, bottom);
    }

    /** Keeps the side of the plane where {@code a x + b y + d >= 0}, in the current modelview's coordinates. */
    private static void plane(int index, double a, double b, double d) {
        PLANE.clear();
        PLANE.put(a).put(b).put(0).put(d).flip();
        GL11.glClipPlane(GL11.GL_CLIP_PLANE0 + index, PLANE);
        GL11.glEnable(GL11.GL_CLIP_PLANE0 + index);
    }

    @Override
    public void unclip() {
        for (int index = 0; index < PLANES; index++) {
            GL11.glDisable(GL11.GL_CLIP_PLANE0 + index);
        }
    }
}
