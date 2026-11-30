package cc.recte.module.impl.overlay;

/**
 * The crosshair's angle in radians: a continuous spin plus quarter turns queued by clicks. Each turn is a cubic
 * Hermite curve that starts at the angle and speed of the turn in progress and comes to rest, so quick clicks blend
 * into one motion instead of restarting it. Times are {@link System#nanoTime} values.
 */
public final class CrosshairRotation {
    private static final double FULL_TURN = Math.PI * 2;
    private static final double QUARTER_TURN = Math.PI / 2;
    /** Longest frame step the spin takes, so a pause or a hidden crosshair does not jump it forward. */
    private static final double MAX_SPIN_STEP_SECONDS = 0.1;

    private double spin;
    private long lastSpinNanos;
    private boolean turning;
    private long turnStartNanos;
    private double turnFrom;
    private double turnTo;
    /** Radians per second at the start of the current turn. */
    private double turnStartSpeed;

    /** Advances the spin to now; 0 while disabled. */
    public double spin(boolean enabled, double degreesPerSecond, long nowNanos) {
        if (!enabled) {
            spin = 0;
            lastSpinNanos = nowNanos;
            return 0;
        }
        double seconds = Math.max(0, Math.min(MAX_SPIN_STEP_SECONDS, (nowNanos - lastSpinNanos) / 1e9));
        lastSpinNanos = nowNanos;
        spin = (spin + seconds * Math.toRadians(degreesPerSecond)) % FULL_TURN;
        return spin;
    }

    /** Starts a quarter turn lasting the given seconds, continuing from wherever the current turn is. */
    public void queueTurn(long nowNanos, double seconds) {
        double progress = turning ? progress(nowNanos, seconds) : 1;
        double angle = turnAngleAt(progress, seconds);
        double wholeTurns = Math.floor(angle / FULL_TURN) * FULL_TURN;
        turnStartSpeed = turnSpeedAt(progress, seconds);
        turnFrom = angle - wholeTurns;
        turnTo = turnTo - wholeTurns + QUARTER_TURN;
        turnStartNanos = nowNanos;
        turning = true;
    }

    /** The click-turn angle at now; the angle the last turn came to rest at while disabled. */
    public double turnAngle(boolean enabled, double seconds, long nowNanos) {
        if (!enabled || !turning) {
            return turnTo;
        }
        return turnAngleAt(progress(nowNanos, seconds), seconds);
    }

    public void resetTurn() {
        turning = false;
        turnFrom = 0;
        turnTo = 0;
        turnStartSpeed = 0;
    }

    public void reset() {
        spin = 0;
        resetTurn();
    }

    private double progress(long nowNanos, double seconds) {
        return Math.max(0, Math.min(1, (nowNanos - turnStartNanos) / 1e9 / seconds));
    }

    private double turnAngleAt(double t, double seconds) {
        double t2 = t * t;
        double t3 = t2 * t;
        return (2 * t3 - 3 * t2 + 1) * turnFrom
                + (t3 - 2 * t2 + t) * turnStartSpeed * seconds
                + (3 * t2 - 2 * t3) * turnTo;
    }

    private double turnSpeedAt(double t, double seconds) {
        double t2 = t * t;
        return ((6 * t2 - 6 * t) * turnFrom
                + (3 * t2 - 4 * t + 1) * turnStartSpeed * seconds
                + (6 * t - 6 * t2) * turnTo) / seconds;
    }
}
