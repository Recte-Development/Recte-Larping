package cc.recte.fabric.guiworld;

import cc.recte.module.impl.guiworld.Homography;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/**
 * GUI drawn through a {@link Homography}: content between {@link #begin} and {@link #end} gets strata of its own,
 * and the GUI renderer draws those strata's meshes with the homography in their model-view matrix, so the GPU
 * divides by its depth and textures and colors follow the perspective. Strata are counted in the frame's one GUI
 * state; everything here runs on the render thread.
 */
public final class GuiWarps {
    /**
     * Depth GUI vertices are drawn at, in view space. Vanilla puts them at -11000, its projection's far plane; the
     * perspective divide would push some just past it, so warped ones sit a unit nearer.
     */
    private static final float WARPED_DEPTH = -10999.0f;
    private static final List<Range> RANGES = new ArrayList<Range>();
    private static Range open;
    /** The stratum the GUI state is walking, set as it starts each one. */
    private static int walking = -1;
    private static boolean measuring;
    private static int[] measured;

    private GuiWarps() {
    }

    /** Starts strata drawn through the homography; with {@code measure} on, records the bounds of what they hold. */
    public static void begin(GuiGraphics graphics, Homography warp, boolean measure) {
        if (open != null) {
            throw new IllegalStateException("A warped GUI is already being drawn");
        }
        graphics.nextStratum();
        open = new Range(strata(graphics), warp);
        measuring = measure;
        measured = null;
    }

    /** Ends the strata {@link #begin} started; returns what they held, {left, top, right, bottom}, if measured. */
    public static double[] end(GuiGraphics graphics) {
        open.last = strata(graphics);
        RANGES.add(open);
        open = null;
        measuring = false;
        graphics.nextStratum();
        int[] bounds = measured;
        measured = null;
        return bounds == null ? null : new double[]{bounds[0], bounds[1], bounds[2], bounds[3]};
    }

    /** What is drawn from here to {@link #end} is warped but not measured. */
    public static void stopMeasuring() {
        measuring = false;
    }

    private static int strata(GuiGraphics graphics) {
        return ((GuiRenderStateAccess) graphics.guiRenderState).recte$guiworld$strataCount() - 1;
    }

    /** The GUI state was reset for a new frame or after drawing one. */
    public static void reset() {
        RANGES.clear();
        open = null;
        measuring = false;
        measured = null;
        walking = -1;
    }

    /** An element was placed in the GUI state with these bounds. */
    public static void placed(ScreenRectangle bounds) {
        if (!measuring || bounds == null) {
            return;
        }
        if (measured == null) {
            measured = new int[]{bounds.left(), bounds.top(), bounds.right(), bounds.bottom()};
        } else {
            measured[0] = Math.min(measured[0], bounds.left());
            measured[1] = Math.min(measured[1], bounds.top());
            measured[2] = Math.max(measured[2], bounds.right());
            measured[3] = Math.max(measured[3], bounds.bottom());
        }
    }

    public static void walk(int stratum) {
        walking = stratum;
    }

    /** The homography of the stratum being walked, or null. */
    public static Homography walked() {
        for (Range range : RANGES) {
            if (walking >= range.first && walking <= range.last) {
                return range.warp;
            }
        }
        return null;
    }

    /**
     * Vanilla's GUI model-view matrix with the homography in front of it: GUI point {@code (x, y)} goes to
     * {@code (X, Y, depth W, W)}, which the orthographic projection and the divide turn into {@code (X / W, Y / W)}.
     */
    public static Matrix4f modelView(Homography warp) {
        return new Matrix4f(
                (float) warp.m00(), (float) warp.m10(), (float) (WARPED_DEPTH * warp.m20()), (float) warp.m20(),
                (float) warp.m01(), (float) warp.m11(), (float) (WARPED_DEPTH * warp.m21()), (float) warp.m21(),
                0, 0, 0, 0,
                (float) warp.m02(), (float) warp.m12(), (float) (WARPED_DEPTH * warp.m22()), (float) warp.m22());
    }

    /** Where a clip rectangle of warped GUI lands on screen: the bounds of its warped corners. */
    public static ScreenRectangle scissor(Homography warp, ScreenRectangle clip) {
        double[] bounds = warp.bounds(clip.left(), clip.top(), clip.right(), clip.bottom());
        if (bounds[0] == Homography.OFFSCREEN) {
            return ScreenRectangle.empty();
        }
        int left = (int) Math.floor(bounds[0]);
        int top = (int) Math.floor(bounds[1]);
        return new ScreenRectangle(left, top, Math.max(0, (int) Math.ceil(bounds[2]) - left),
                Math.max(0, (int) Math.ceil(bounds[3]) - top));
    }

    private static final class Range {
        final int first;
        int last;
        final Homography warp;

        Range(int first, Homography warp) {
            this.first = first;
            this.last = first;
            this.warp = warp;
        }
    }
}
