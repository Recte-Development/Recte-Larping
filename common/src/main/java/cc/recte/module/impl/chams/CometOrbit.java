package cc.recte.module.impl.chams;

/**
 * Where SelfVisuals' three comets have been: their offsets from the player's anchor, sampled every 1/120 s into a
 * ring buffer, so a trail can be re-anchored to wherever the player is drawn each frame. Offsets are x and z in
 * blocks around the anchor and y from 0 (the low end of the orbit) to 1 (the high end).
 */
public final class CometOrbit {
    public static final int COMETS = 3;
    static final int CAPACITY = 256;
    private static final double STEP = 1 / 120.0;

    /** x, y, z per sample, oldest first from {@link #start}, per comet. */
    private final double[][] samples = new double[COMETS][CAPACITY * 3];
    private final double[] times = new double[CAPACITY];
    private final double[] heads = new double[COMETS * 3];
    private int start;
    private int count;
    private double lastTime = Double.NaN;
    private double sampleTime;
    private double startTime;
    private double angle;
    private double lastRadius;

    public void reset() {
        start = 0;
        count = 0;
        lastTime = Double.NaN;
        angle = 0;
    }

    /**
     * Turns the orbit on to {@code time} seconds at {@code orbitsPerSecond}, adds the samples due since the last
     * update with the angle and radius interpolated between the two, and drops samples older than
     * {@code trailSeconds}. A clock that went back, or a gap of more than a second, starts over.
     */
    public void update(double time, double orbitsPerSecond, double radius, double trailSeconds) {
        if (!Double.isNaN(lastTime) && (time < lastTime || time - lastTime > 1)) {
            reset();
        }
        if (Double.isNaN(lastTime)) {
            lastTime = time;
            sampleTime = time;
            startTime = time;
            lastRadius = radius;
            add(time, angle, radius);
        }
        double elapsed = time - lastTime;
        double nextAngle = angle + elapsed * orbitsPerSecond * Math.PI * 2;
        while (sampleTime + STEP <= time) {
            sampleTime += STEP;
            double u = elapsed > 0 ? Math.max(0, Math.min(1, (sampleTime - lastTime) / elapsed)) : 1;
            add(sampleTime, angle + (nextAngle - angle) * u, lastRadius + (radius - lastRadius) * u);
        }
        angle = nextAngle;
        for (int comet = 0; comet < COMETS; comet++) {
            offset(angle, radius, comet, heads, comet * 3);
        }
        lastTime = time;
        lastRadius = radius;
        while (count > 0 && time - times[start] > trailSeconds) {
            start = (start + 1) % CAPACITY;
            count--;
        }
    }

    private void add(double time, double angle, double radius) {
        if (count == CAPACITY) {
            start = (start + 1) % CAPACITY;
            count--;
        }
        int slot = (start + count++) % CAPACITY;
        times[slot] = time;
        for (int comet = 0; comet < COMETS; comet++) {
            offset(angle, radius, comet, samples[comet], slot * 3);
        }
    }

    /** The comets are a third of a turn apart and rise and fall at 0.65 times the orbit's rate. */
    private static void offset(double angle, double radius, int comet, double[] out, int at) {
        double phase = comet * Math.PI * 2 / 3;
        out[at] = Math.cos(angle + phase) * radius;
        out[at + 1] = 0.5 + 0.5 * Math.sin(angle * 0.65 + phase);
        out[at + 2] = Math.sin(angle + phase) * radius;
    }

    /** Eases from 0 to 1 over the first 0.15 s after a start; 0 before the first update. */
    public double fadeIn(double time) {
        if (Double.isNaN(lastTime)) {
            return 0;
        }
        double u = Math.max(0, Math.min(1, (time - startTime) / 0.15));
        return u * u * (3 - 2 * u);
    }

    /** Samples kept, oldest first. */
    public int sampleCount() {
        return count;
    }

    public double sampleTime(int index) {
        return times[(start + index) % CAPACITY];
    }

    /** Component 0, 1 or 2 (x, y, z) of a sample's offset. */
    public double sample(int comet, int index, int component) {
        return samples[comet][(start + index) % CAPACITY * 3 + component];
    }

    /** Component 0, 1 or 2 of a comet's offset now. */
    public double head(int comet, int component) {
        return heads[comet * 3 + component];
    }
}
