package cc.recte.module.impl.terrain;

import java.util.Arrays;

/**
 * Where the player walked on the ground recently: up to 47 sampled footsteps plus the current position, written
 * to the material block for the snow shader to clear powder around. Footsteps fade back in over the trail time.
 */
public final class SnowTrail {
    /** Tracks the shader reads: the stored footsteps plus the current position. */
    public static final int TRACKS = 48;
    /** Floats {@link #write} fills: count, bounds, then each track as x, y, z, strength. */
    public static final int FLOATS = 8 + TRACKS * 4;
    /** A new footstep is stored once the player moved this far from the last one, in blocks. */
    private static final double SPACING = 0.45;
    /** Tracks further than this from the camera are left out, in blocks. */
    private static final double REACH = 96;
    /** Bounds grow by this much so the shader's soft edge fits inside them, in blocks. */
    private static final float BOUNDS_MARGIN = 1.8f;

    private final double[] x = new double[TRACKS - 1];
    private final double[] y = new double[TRACKS - 1];
    private final double[] z = new double[TRACKS - 1];
    private final boolean[] used = new boolean[TRACKS - 1];
    private final double[] time = new double[TRACKS - 1];
    private int count;
    private int head;
    private int last = -1;
    private boolean hasLatest;
    private double latestX, latestY, latestZ;
    private boolean hasSample;
    private double sampleX, sampleY, sampleZ;
    private boolean onGround;
    private double lastTime = Double.NaN;

    public int size() {
        return count;
    }

    public void clear() {
        Arrays.fill(used, false);
        count = 0;
        head = 0;
        last = -1;
        hasLatest = false;
        hasSample = false;
        onGround = false;
        lastTime = Double.NaN;
    }

    /**
     * Records a tick's feet position. Footsteps older than {@code lifetime} seconds expire; a teleport (more than
     * three blocks) or time running backwards starts a new trail.
     */
    public void record(double feetX, double feetY, double feetZ, boolean walking, double seconds, double lifetime) {
        if (Double.isNaN(seconds) || Double.isInfinite(seconds) || !isFinite(feetX + feetY + feetZ)) {
            clear();
            return;
        }
        if (!Double.isNaN(lastTime) && (seconds < lastTime
                || hasLatest && distanceSquared(latestX, latestY, latestZ, feetX, feetY, feetZ) > 9)) {
            clear();
        }
        lastTime = seconds;
        hasLatest = true;
        latestX = feetX;
        latestY = feetY;
        latestZ = feetZ;
        for (int i = 0; i < used.length; i++) {
            if (used[i] && seconds - time[i] >= lifetime) {
                used[i] = false;
                count--;
            }
        }
        onGround = walking;
        if (!walking) {
            hasSample = false;
        } else if (hasSample && used[last]
                && distanceSquared(sampleX, sampleY, sampleZ, feetX, feetY, feetZ) < SPACING * SPACING) {
            time[last] = seconds;
        } else {
            if (!used[head]) {
                count++;
            }
            used[head] = true;
            x[head] = feetX;
            y[head] = feetY;
            z[head] = feetZ;
            time[head] = seconds;
            last = head;
            head = (head + 1) % used.length;
            hasSample = true;
            sampleX = feetX;
            sampleY = feetY;
            sampleZ = feetZ;
        }
    }

    /**
     * Writes {@link #FLOATS} values at {@code offset}: the track count, the tracks' bounds around the camera
     * (min x, min z, max x, max z, grown by a margin), and each track relative to the camera with a strength that
     * stays full for the first 65% of its life and then fades. The current position is written while the player
     * stood on the ground at the last tick; {@code active} false writes no tracks.
     */
    public void write(float[] out, int offset, double cameraX, double cameraY, double cameraZ,
                      double currentX, double currentY, double currentZ,
                      double seconds, double lifetime, boolean active) {
        int written = 0;
        float minX = Float.POSITIVE_INFINITY;
        float minZ = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY;
        float maxZ = Float.NEGATIVE_INFINITY;
        int track = offset + 8;
        for (int i = -1; i < used.length && active; i++) {
            double px;
            double py;
            double pz;
            float strength;
            if (i < 0) {
                if (!onGround) {
                    continue;
                }
                px = currentX;
                py = currentY;
                pz = currentZ;
                strength = 1f;
            } else {
                if (!used[i]) {
                    continue;
                }
                px = x[i];
                py = y[i];
                pz = z[i];
                strength = (float) Math.max(0, Math.min(1, 1 - (seconds - time[i]) / Math.max(0.1, lifetime)));
            }
            strength = strength >= 0.35f ? 1f : strength / 0.35f;
            if (strength <= 0f || distanceSquared(px, py, pz, cameraX, cameraY, cameraZ) > REACH * REACH) {
                continue;
            }
            float rx = (float) (px - cameraX);
            float ry = (float) (py - cameraY);
            float rz = (float) (pz - cameraZ);
            out[track] = rx;
            out[track + 1] = ry;
            out[track + 2] = rz;
            out[track + 3] = strength;
            track += 4;
            minX = Math.min(minX, rx);
            maxX = Math.max(maxX, rx);
            minZ = Math.min(minZ, rz);
            maxZ = Math.max(maxZ, rz);
            written++;
        }
        Arrays.fill(out, track, offset + FLOATS, 0f);
        out[offset] = written;
        out[offset + 1] = 0f;
        out[offset + 2] = 0f;
        out[offset + 3] = 0f;
        out[offset + 4] = written == 0 ? 0f : minX - BOUNDS_MARGIN;
        out[offset + 5] = written == 0 ? 0f : minZ - BOUNDS_MARGIN;
        out[offset + 6] = written == 0 ? 0f : maxX + BOUNDS_MARGIN;
        out[offset + 7] = written == 0 ? 0f : maxZ + BOUNDS_MARGIN;
    }

    private static boolean isFinite(double value) {
        return !Double.isNaN(value) && !Double.isInfinite(value);
    }

    private static double distanceSquared(double ax, double ay, double az, double bx, double by, double bz) {
        double dx = ax - bx;
        double dy = ay - by;
        double dz = az - bz;
        return dx * dx + dy * dy + dz * dz;
    }
}
