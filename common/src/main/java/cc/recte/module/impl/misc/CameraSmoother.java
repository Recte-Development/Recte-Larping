package cc.recte.module.impl.misc;

/** A camera pivot that trails a moving target. Positions are in blocks; rotation is not involved. */
public final class CameraSmoother {
    private static final double MAX_STEP_SECONDS = 0.05;

    private boolean placed;
    private double x;
    private double y;
    private double z;
    private double verticalVelocity;

    /** The next advance jumps straight to its target. */
    public void clear() {
        placed = false;
        verticalVelocity = 0;
    }

    /**
     * Moves the pivot toward the target over the elapsed time, of which at most 0.05 s counts. The default mode lags
     * each axis exponentially: the factors are how much of the distance is left after 1/60 s. The smooth mode
     * follows horizontally at the horizontal speed in blocks per second but never more than a block behind, and
     * vertically with a critically damped spring, moving at most 4 times the vertical speed per second while more
     * than 6 blocks off.
     */
    public void advance(double targetX, double targetY, double targetZ, double seconds, boolean smoothMode,
                        double horizontalFactor, double verticalFactor, double horizontalSpeed, double verticalSpeed) {
        if (!Double.isFinite(targetX) || !Double.isFinite(targetY) || !Double.isFinite(targetZ)) {
            clear();
            x = targetX;
            y = targetY;
            z = targetZ;
            return;
        }
        if (!placed) {
            placed = true;
            x = targetX;
            y = targetY;
            z = targetZ;
            return;
        }
        double t = Math.max(0, Math.min(MAX_STEP_SECONDS, seconds));
        if (t <= 0) {
            return;
        }
        if (!smoothMode) {
            double horizontalLag = Math.pow(horizontalFactor, t * 60);
            double verticalLag = Math.pow(verticalFactor, t * 60);
            x = targetX + (x - targetX) * horizontalLag;
            y = targetY + (y - targetY) * verticalLag;
            z = targetZ + (z - targetZ) * horizontalLag;
            return;
        }
        double dx = targetX - x;
        double dz = targetZ - z;
        double distance = Math.hypot(dx, dz);
        double step = Math.max(horizontalSpeed * t, distance - 1);
        double share = distance > step && distance >= 1.0E-5 ? step / distance : 1;
        x += dx * share;
        z += dz * share;
        y = followVertically(targetY, t, verticalSpeed);
    }

    // The spring is the polynomial approximation Unity's SmoothDamp uses.
    private double followVertically(double target, double t, double speed) {
        if (Math.abs(target - y) > 6) {
            double limit = speed * t * 4;
            verticalVelocity = 0;
            return y + Math.max(-limit, Math.min(limit, target - y));
        }
        double omega = 2 / Math.max(0.06, 0.42 / Math.max(0.1, speed));
        double w = omega * t;
        double decay = 1 / (1 + w + 0.48 * w * w + 0.235 * w * w * w);
        double change = y - target;
        double push = (verticalVelocity + omega * change) * t;
        verticalVelocity = (verticalVelocity - omega * push) * decay;
        double next = target + (change + push) * decay;
        if (target - y > 0 == next - target > 0) {
            verticalVelocity = 0;
            return target;
        }
        return next;
    }

    public double x() {
        return x;
    }

    public double y() {
        return y;
    }

    public double z() {
        return z;
    }
}
