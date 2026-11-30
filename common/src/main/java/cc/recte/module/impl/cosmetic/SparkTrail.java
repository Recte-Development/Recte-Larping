package cc.recte.module.impl.cosmetic;

import cc.recte.module.impl.effect.Sprite;

import java.util.ArrayDeque;
import java.util.Iterator;
import java.util.Random;

/**
 * Sparks a pet drops behind it: they stay where they were dropped, rise a little, shrink and fade over their life
 * and all turn together. The oldest go first once {@link #MAX} are alive. Drawn as star sprites from the effects
 * atlas.
 */
final class SparkTrail {
    static final int MAX = 96;

    private final ArrayDeque<Spark> sparks = new ArrayDeque<Spark>();

    void clear() {
        sparks.clear();
    }

    boolean isEmpty() {
        return sparks.isEmpty();
    }

    int size() {
        return sparks.size();
    }

    /** Drops sparks older than their life at this time. */
    void expire(double time) {
        for (Iterator<Spark> it = sparks.iterator(); it.hasNext(); ) {
            Spark spark = it.next();
            if (time - spark.birth > spark.lifetime) {
                it.remove();
            }
        }
    }

    /** A spark scattered around the point by spread, living 0.8 to 1.6 seconds. */
    void add(double x, double y, double z, double spread, double time, int color, Random random) {
        Spark spark = new Spark();
        spark.x = x + random.nextGaussian() * spread;
        spark.y = y + random.nextGaussian() * spread;
        spark.z = z + random.nextGaussian() * spread;
        spark.birth = time;
        spark.lifetime = 0.8 + random.nextDouble() * 0.8;
        spark.size = (float) (0.8 + random.nextDouble() * 0.8);
        spark.color = color;
        sparks.addLast(spark);
        while (sparks.size() > MAX) {
            sparks.removeFirst();
        }
    }

    /**
     * Star sprites facing the camera along its right and up axes, oldest first. A spark's alpha is its remaining
     * life squared times strength; a glow pass draws them again with {@code spread} &gt; 1 and a lower
     * {@code opacity}.
     */
    void emit(QuadSink sink, double cameraX, double cameraY, double cameraZ, float[] right, float[] up, double time,
            double size, float strength, float spread, float opacity) {
        float cos = (float) Math.cos(time);
        float sin = (float) Math.sin(time);
        for (Spark spark : sparks) {
            float life = (float) Math.max(0, Math.min(1, 1 - (time - spark.birth) / spark.lifetime));
            float half = (float) (0.035 * size * life * spark.size) * spread;
            if (half <= 0) {
                continue;
            }
            int color = Argb.withAlpha(spark.color, (int) (Math.min(1, life * life * strength * opacity) * 255));
            float x = (float) (spark.x - cameraX);
            float y = (float) (spark.y + 0.08 * (1 - life) - cameraY);
            float z = (float) (spark.z - cameraZ);
            for (int corner = 0; corner < 4; corner++) {
                int sx = corner == 1 || corner == 2 ? 1 : -1;
                int sy = corner < 2 ? -1 : 1;
                float a = (sx * cos - sy * sin) * half;
                float b = (sx * sin + sy * cos) * half;
                sink.vertex(x + right[0] * a + up[0] * b, y + right[1] * a + up[1] * b, z + right[2] * a + up[2] * b,
                        sx < 0 ? Sprite.STAR.u0 : Sprite.STAR.u1, sy < 0 ? Sprite.STAR.v1 : Sprite.STAR.v0, color);
            }
        }
    }

    private static final class Spark {
        double x;
        double y;
        double z;
        double birth;
        double lifetime;
        float size;
        int color;
    }
}
