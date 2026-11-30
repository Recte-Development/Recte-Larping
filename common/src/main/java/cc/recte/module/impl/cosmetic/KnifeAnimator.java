package cc.recte.module.impl.cosmetic;

/**
 * Which clip a held model plays: the equip clip after it is drawn, then idle, the inspect clip on request, and the
 * attack clip while vanilla's attack animation runs. Times are seconds on the game clock.
 */
final class KnifeAnimator {
    static final int IDLE = 0;
    static final int EQUIP = 1;
    static final int INSPECT = 2;
    static final int ATTACK = 3;
    /** A longer gap between frames means the hand was not drawn, so a clip in progress is dropped. */
    private static final double MAX_FRAME_GAP = 0.500001;

    private Object token;
    private KnifeModel model;
    private int phase = IDLE;
    private double phaseStart;
    private double lastTime = Double.NaN;
    private double inspectDuration;
    private final Frame frame = new Frame();

    void reset() {
        token = null;
        model = null;
        lastTime = Double.NaN;
        phase = IDLE;
    }

    /** Cancels equip and inspect: the next update idles unless an attack is under way. */
    void beginHold() {
        if (token != null) {
            phase = ATTACK;
        }
    }

    /** Starts the inspect clip if the model is idle; speed 2 plays it at the reference's showcase tempo. */
    boolean startInspect(double time, double speed) {
        if (token == null || phase != IDLE) {
            return false;
        }
        phase = INSPECT;
        phaseStart = time;
        double tempo = Double.isNaN(speed) || Double.isInfinite(speed) ? 2 : Math.max(0.5, Math.min(2, speed));
        inspectDuration = model.inspectSeconds / (model.inspectRate * tempo);
        return true;
    }

    /**
     * The clip and progress for this frame. A new token or model restarts the equip clip; attack is vanilla's attack
     * progress for this hand. The returned frame is reused by the next call.
     */
    Frame update(Object token, KnifeModel model, double time, float attack, boolean idleMotion) {
        boolean wasInspecting = frame.stage == INSPECT;
        frame.clear();
        if (token == null) {
            reset();
            return frame;
        }
        if (Double.isNaN(time) || Double.isInfinite(time)) {
            time = 0;
        }
        if (token != this.token || model != this.model) {
            wasInspecting = false;
            this.token = token;
            this.model = model;
            phase = EQUIP;
            phaseStart = time;
        } else if (!Double.isNaN(lastTime) && (time < lastTime || time - lastTime > MAX_FRAME_GAP)) {
            wasInspecting = false;
            phase = IDLE;
        }
        lastTime = time;
        float progress = Float.isNaN(attack) || Float.isInfinite(attack) ? 0 : Math.max(0, Math.min(1, attack));
        frame.interrupted = wasInspecting && (phase == ATTACK || progress > 0);
        if (progress > 0) {
            phase = ATTACK;
        } else if (phase == ATTACK) {
            phase = IDLE;
        }
        if (phase == EQUIP) {
            float equip = (float) Math.max(0, Math.min(1, (time - phaseStart) / model.equipSeconds));
            frame.stage = EQUIP;
            frame.progress = equip;
            if (equip >= 1) {
                phase = IDLE;
            }
        } else if (phase == INSPECT) {
            float inspect = (float) Math.max(0, Math.min(1, (time - phaseStart) / inspectDuration));
            frame.stage = INSPECT;
            frame.progress = inspect;
            if (inspect >= 1) {
                // The clip's last frame is the idle pose, so idle takes over without a jump.
                phase = IDLE;
                frame.clear();
            }
        } else if (phase == ATTACK) {
            frame.stage = ATTACK;
            frame.progress = progress;
        }
        if (idleMotion && phase == IDLE) {
            frame.bob += 0.003f * (float) Math.sin(time * 1.8);
        }
        return frame;
    }

    static final class Frame {
        int stage;
        float progress;
        /** Breathing offset added to the hand's height. */
        float bob;
        /** An inspect was cut short this frame, by an attack or a hold. */
        boolean interrupted;

        private void clear() {
            stage = IDLE;
            progress = 0;
            bob = 0;
            interrupted = false;
        }
    }
}
