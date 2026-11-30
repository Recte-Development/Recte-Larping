package cc.recte.module.impl.effect.finisher;

import cc.recte.module.impl.effect.EffectWorld;

import java.util.Arrays;

/**
 * Ground heights in the 25 by 25 block columns around a death spot, found by short downward rays, a few
 * dozen columns a tick in the order they were asked for. Unknown columns read as NaN.
 */
final class GroundMap {
    private static final int SPAN = 12;
    private static final int SIZE = SPAN * 2 + 1;
    private static final int SAMPLES_PER_TICK = 48;

    private final double originX, originY, originZ;
    private final int baseX, baseZ;
    private final float[] heights = new float[SIZE * SIZE];
    private final boolean[] queued = new boolean[SIZE * SIZE];
    private final int[] order = new int[SIZE * SIZE];
    private int queuedCount;
    private int sampledCount;
    private final double[] hit = new double[6];

    GroundMap(double originX, double originY, double originZ) {
        this.originX = originX;
        this.originY = originY;
        this.originZ = originZ;
        baseX = (int) Math.floor(originX) - SPAN;
        baseZ = (int) Math.floor(originZ) - SPAN;
        Arrays.fill(heights, Float.NaN);
    }

    /** Queues the column containing the point. */
    void request(double x, double z) {
        int i = index(x, z);
        if (i >= 0 && !queued[i]) {
            queued[i] = true;
            order[queuedCount++] = i;
        }
    }

    /** Queues every column whose center is within {@code radius} of the origin, nearest first. */
    void requestDisc(float radius) {
        int reach = (int) Math.ceil(radius);
        int cx = (int) Math.floor(originX);
        int cz = (int) Math.floor(originZ);
        for (int ring = 0; ring <= reach; ring++) {
            for (int dx = -ring; dx <= ring; dx++) {
                for (int dz = -ring; dz <= ring; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) {
                        continue;
                    }
                    double x = cx + dx + 0.5;
                    double z = cz + dz + 0.5;
                    if ((x - originX) * (x - originX) + (z - originZ) * (z - originZ) <= radius * radius) {
                        request(x, z);
                    }
                }
            }
        }
    }

    void tick(EffectWorld world) {
        int end = Math.min(queuedCount, sampledCount + SAMPLES_PER_TICK);
        for (; sampledCount < end; sampledCount++) {
            int i = order[sampledCount];
            double x = baseX + i % SIZE + 0.5;
            double z = baseZ + i / SIZE + 0.5;
            if (world.raycast(x, originY + 1.25, z, x, originY - 4.5, z, hit) && hit[4] > 0.5) {
                heights[i] = (float) hit[1];
            }
        }
    }

    /** The ground height of the column containing the point, or NaN when unknown. */
    float at(double x, double z) {
        int i = index(x, z);
        return i < 0 ? Float.NaN : heights[i];
    }

    /** The ground under the origin, or the origin's own height while unknown. */
    float center() {
        float h = at(originX, originZ);
        return Float.isNaN(h) ? (float) originY : h;
    }

    private int index(double x, double z) {
        int col = (int) Math.floor(x) - baseX;
        int row = (int) Math.floor(z) - baseZ;
        if (col < 0 || row < 0 || col >= SIZE || row >= SIZE) {
            return -1;
        }
        return row * SIZE + col;
    }
}
