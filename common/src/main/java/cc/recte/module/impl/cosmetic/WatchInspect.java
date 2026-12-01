package cc.recte.module.impl.cosmetic;

/**
 * How far the watch is raised to the eye during its inspect: eased in and out over the inspect's progress, and
 * released over {@link #RELEASE_SECONDS} when an attack or a hold cuts it short.
 */
final class WatchInspect {
    private static final double RELEASE_SECONDS = 0.14;

    private float weight;
    private float releaseWeight;
    private double releaseStart = Double.NaN;
    /** The inspect's progress 0..1 as of the last update. */
    float phase;
    /** How far the watch is raised, 0..1, as of the last update. */
    float raised;

    void reset() {
        phase = weight = releaseWeight = raised = 0;
        releaseStart = Double.NaN;
    }

    void update(KnifeAnimator.Frame frame, double time) {
        if (frame.stage == KnifeAnimator.INSPECT) {
            releaseStart = Double.NaN;
            phase = frame.progress;
            weight = NoveltyPose.easeInOut(phase);
            raised = weight;
            return;
        }
        if (frame.interrupted && weight > 0) {
            releaseStart = time;
            releaseWeight = weight;
        }
        weight = 0;
        raised = 0;
        if (Double.isNaN(releaseStart) || Double.isNaN(time) || Double.isInfinite(time)) {
            return;
        }
        float released = (float) Math.max(0, Math.min(1, (time - releaseStart) / RELEASE_SECONDS));
        if (released < 1 && time >= releaseStart) {
            raised = releaseWeight * (1 - KnifePose.smoothstep(released));
        } else {
            releaseStart = Double.NaN;
        }
    }
}
