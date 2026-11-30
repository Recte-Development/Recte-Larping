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
    private static final FloatBuffer MATRIX = BufferUtils.createFloatBuffer(16);
    private static final DoubleBuffer PLANE = BufferUtils.createDoubleBuffer(4);
    private static final int PLANES = 4;

    /**
     * Multiplies the homography onto the GUI projection, until {@link #pop}. Eye-space z is moved by the depth so
     * that, after the divide, everything drawn at the GUI's plane keeps the depth it would have had flat.
     */
    public static void push(Homography warp) {
        MATRIX.clear();
        MATRIX.put((float) warp.m00()).put((float) warp.m10()).put(GUI_DEPTH * (float) warp.m20()).put((float) warp.m20());
        MATRIX.put((float) warp.m01()).put((float) warp.m11()).put(GUI_DEPTH * (float) warp.m21()).put((float) warp.m21());
        MATRIX.put(0).put(0).put(1).put(0);
        MATRIX.put((float) warp.m02()).put((float) warp.m12()).put(GUI_DEPTH * (float) (warp.m22() - 1.0))
                .put((float) warp.m22());
        MATRIX.flip();
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.pushMatrix();
        GL11.glMultMatrix(MATRIX);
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
