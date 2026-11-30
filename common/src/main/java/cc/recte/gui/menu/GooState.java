package cc.recte.gui.menu;

/**
 * How a label's goo moves, as the reference times it: it follows a smoothed copy of the pointer, swells with the
 * pointer's nearness, and on the label nearest the pointer gathers a droplet that grows as the other labels fall
 * away. With motion off everything jumps to where it is going.
 */
final class GooState {
    /** GUI pixels from the label's box at which the goo begins. */
    static final double REACH = 56.0;
    private static final double POINTER_TAU_MILLIS = 45.0;
    private static final double AMOUNT_TAU_MILLIS = 110.0;
    /** Below this the goo counts as gone: the pointer copy jumps instead of trailing in from far away. */
    private static final double RESTING = 0.01;
    private static final double GONE = 0.002;

    private float pointerX;
    private float pointerY;
    private double near;
    private double drop;
    private long lastNanos;

    /**
     * Advances to {@code nowNanos}. Positions are GUI pixels; the box is the label's before it leans;
     * {@code otherDistance} is the pointer's distance to the nearest other label, and {@code unit} the label's
     * reference unit in GUI pixels.
     */
    void update(long nowNanos, boolean pointerActive, boolean motion, float mouseX, float mouseY, float left,
                float top, float right, float bottom, boolean nearest, double otherDistance, float unit) {
        double nearTarget = 0.0;
        double dropTarget = 0.0;
        if (pointerActive) {
            nearTarget = nearness(distanceToBox(mouseX, mouseY, left, top, right, bottom));
            if (nearest) {
                dropTarget = Math.max(0.0, Math.min(nearTarget, (otherDistance - 3.0) / (4.6 * unit)));
            }
        }
        double elapsedMillis = lastNanos == 0L ? Double.POSITIVE_INFINITY : (nowNanos - lastNanos) / 1e6;
        lastNanos = nowNanos;
        if (pointerActive) {
            if (near < RESTING) {
                pointerX = mouseX;
                pointerY = mouseY;
            }
            double follow = motion ? 1.0 - Math.exp(-elapsedMillis / POINTER_TAU_MILLIS) : 1.0;
            pointerX += (float) ((mouseX - pointerX) * follow);
            pointerY += (float) ((mouseY - pointerY) * follow);
        }
        double follow = motion ? 1.0 - Math.exp(-elapsedMillis / AMOUNT_TAU_MILLIS) : 1.0;
        near += (nearTarget - near) * follow;
        drop += (dropTarget - drop) * follow;
        if (near < GONE && nearTarget == 0.0) {
            near = 0.0;
        }
        if (drop < GONE && dropTarget == 0.0) {
            drop = 0.0;
        }
    }

    float pointerX() {
        return pointerX;
    }

    float pointerY() {
        return pointerY;
    }

    /** How near the pointer is, 0 to 1. */
    double near() {
        return near;
    }

    /** The droplet's strength, 0 to 1. */
    double drop() {
        return drop;
    }

    /**
     * The label that gets the droplet: one under the pointer if any, else the one nearest it; -1 without labels.
     * {@code distances} are the pointer's distances to each label's box.
     */
    static int nearest(boolean[] underPointer, double[] distances) {
        int nearest = -1;
        double nearestRank = Double.POSITIVE_INFINITY;
        for (int i = 0; i < distances.length; i++) {
            double rank = underPointer[i] ? -1.0 : distances[i];
            if (rank < nearestRank) {
                nearest = i;
                nearestRank = rank;
            }
        }
        return nearest;
    }

    /** The smallest of {@code distances} other than the one at {@code index}; infinite when there is none. */
    static double otherDistance(double[] distances, int index) {
        double other = Double.POSITIVE_INFINITY;
        for (int i = 0; i < distances.length; i++) {
            if (i != index) {
                other = Math.min(other, distances[i]);
            }
        }
        return other;
    }

    /** 1 at the box, smoothly down to 0 at {@link #REACH} away. */
    static double nearness(double distance) {
        double t = Math.max(0.0, Math.min(1.0, 1.0 - distance / REACH));
        return t * t * (3.0 - 2.0 * t);
    }

    static double distanceToBox(float pointX, float pointY, float left, float top, float right, float bottom) {
        double dx = Math.max(0.0, Math.max(left - pointX, pointX - right));
        double dy = Math.max(0.0, Math.max(top - pointY, pointY - bottom));
        return Math.hypot(dx, dy);
    }
}
