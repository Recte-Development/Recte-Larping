package cc.recte.module.impl.cosmetic;

/**
 * The Ledger's swivel turning a full circle per swing, and the equip latch the Ledger and the silicone case share:
 * the model follows vanilla's raise once when drawn, then stays up. Times are seconds on the game clock.
 */
final class SwivelSpin {
    private static final double SPIN_SECONDS = 0.5;

    private Object latchToken;
    private float latch;
    private boolean latching;
    private boolean seen;
    private boolean lastTriggered;
    private boolean spinning;
    private int lastIndex;
    private double startAngle;
    private double targetAngle;
    private double startTime;

    void reset() {
        latchToken = null;
        latching = seen = lastTriggered = spinning = false;
    }

    /**
     * How far the model is lowered, 0..1, from vanilla's equip lowering. While switching, vanilla still shows the
     * previous item, and the lowering is passed on as it is.
     */
    float latch(Object token, float equip, boolean switching) {
        float lowered = NoveltyPose.clamp01(equip);
        if (switching) {
            return lowered;
        }
        if (token != latchToken) {
            latchToken = token;
            latch = 1;
            latching = true;
        }
        if (!latching) {
            return 0;
        }
        latch = Math.min(latch, lowered);
        if (latch <= 0.01f) {
            latching = false;
        }
        return latching ? latch : 0;
    }

    /**
     * Starts a turn when this hand's swing starts or restarts with a lower swing index; a new swing in the second
     * half of a turn adds another. The first update after a reset only observes.
     */
    void update(boolean triggered, int index, double time) {
        boolean start = seen && triggered && (!lastTriggered || index < lastIndex);
        seen = true;
        lastTriggered = triggered;
        lastIndex = index;
        if (!start) {
            return;
        }
        if (spinning) {
            if (progress(time) < 0.5) {
                return;
            }
            startAngle = eased(time);
            targetAngle += 360;
        } else {
            startAngle = 0;
            targetAngle = 360;
        }
        startTime = time;
        spinning = true;
    }

    /** The swivel's angle in degrees. */
    float angle(double time) {
        if (!spinning) {
            return 0;
        }
        if (progress(time) >= 1) {
            spinning = false;
            return 0;
        }
        return (float) (eased(time) % 360);
    }

    private double progress(double time) {
        return Math.max(0, Math.min(1, (time - startTime) / SPIN_SECONDS));
    }

    private double eased(double time) {
        double remaining = 1 - progress(time);
        return startAngle + (targetAngle - startAngle) * (1 - remaining * remaining * remaining);
    }
}
