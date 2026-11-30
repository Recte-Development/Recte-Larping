package cc.recte.module.impl.world;

import java.util.Arrays;

/**
 * The box the overlay draws as the target changes: it eases from the box it is showing to the new target, and fades
 * in and out when the target appears or goes away. Boxes are minX, minY, minZ, maxX, maxY, maxZ in world
 * coordinates; times are seconds.
 */
public final class SelectionGlide {
    private static final double FADE_SECONDS = 0.1;
    /** A target further than this from the box on screen, in blocks, is jumped to instead of glided to. */
    private static final double GLIDE_RANGE = 8;

    private final double[] current = new double[6];
    private double[] from;
    private double[] to;
    private double moveStart;
    private double moveSeconds;
    private double alphaFrom;
    private double alphaTo;
    private double alphaStart;
    private double alpha;

    public void reset() {
        from = null;
        to = null;
        alphaFrom = 0;
        alphaTo = 0;
        alpha = 0;
    }

    /**
     * Moves toward the target box (null when nothing is targeted) and returns the box to draw now, or null when
     * there has been no target yet. The returned array is reused by the next call.
     */
    public double[] update(double[] target, double now, double moveSeconds) {
        boolean showing = sample(now);
        if (target != null && !Arrays.equals(target, to)) {
            boolean jump = !showing || alpha < 0.001 || centerDistance(target, current) > GLIDE_RANGE;
            from = jump ? target.clone() : current.clone();
            to = target.clone();
            moveStart = now;
            this.moveSeconds = Math.max(0, moveSeconds);
            if (jump) {
                alphaFrom = 0;
                alphaTo = 1;
                alphaStart = now;
            }
        }
        double targetAlpha = target == null ? 0 : 1;
        if (targetAlpha != alphaTo) {
            alphaFrom = alpha;
            alphaTo = targetAlpha;
            alphaStart = now;
        }
        return sample(now) ? current : null;
    }

    /** Opacity of the box last returned, from 0 to 1. */
    public double alpha() {
        return alpha;
    }

    private boolean sample(double now) {
        if (to == null) {
            alpha = 0;
            return false;
        }
        double move = moveSeconds <= 0 ? 1 : easeOut((now - moveStart) / moveSeconds);
        for (int i = 0; i < 6; i++) {
            current[i] = from[i] + (to[i] - from[i]) * move;
        }
        alpha = alphaFrom + (alphaTo - alphaFrom) * easeOut((now - alphaStart) / FADE_SECONDS);
        return true;
    }

    private static double easeOut(double t) {
        double clamped = Math.max(0, Math.min(1, t));
        double rest = 1 - clamped;
        return 1 - rest * rest * rest;
    }

    private static double centerDistance(double[] a, double[] b) {
        double dx = (a[0] + a[3] - b[0] - b[3]) / 2;
        double dy = (a[1] + a[4] - b[1] - b[4]) / 2;
        double dz = (a[2] + a[5] - b[2] - b[5]) / 2;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
