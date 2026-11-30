package cc.recte.module.impl.cosmetic;

/**
 * A conical hat: three bands of 64 quads from the tip to the rim and a drooping brim, with lighting baked toward the
 * wearer's right-back, and an optional glowing outline along the rim.
 */
final class ConeHat {
    private static final int SEGMENTS = 64;
    /** Per vertex: x, z (unit circle times radius fraction), radius fraction, rise (0 rim .. 1 tip), baked light. */
    private static final float[] SURFACE;
    private static final float[] BRIM;

    static {
        SURFACE = new float[3 * SEGMENTS * 4 * 5];
        int k = 0;
        for (int band = 0; band < 3; band++) {
            float inner = band / 3f;
            float outer = (band + 1) / 3f;
            for (int i = 0; i < SEGMENTS; i++) {
                k = point(SURFACE, k, inner, i, 1 - inner);
                k = point(SURFACE, k, outer, i, 1 - outer);
                k = point(SURFACE, k, outer, i + 1, 1 - outer);
                k = point(SURFACE, k, inner, i + 1, 1 - inner);
            }
        }
        BRIM = new float[SEGMENTS * 4 * 5];
        k = 0;
        for (int i = 0; i < SEGMENTS; i++) {
            k = point(BRIM, k, 0.96f, i, -0.022f);
            k = point(BRIM, k, 1, i, 0);
            k = point(BRIM, k, 1, i + 1, 0);
            k = point(BRIM, k, 0.96f, i + 1, -0.022f);
        }
    }

    private ConeHat() {
    }

    private static int point(float[] table, int k, float radius, int segment, float rise) {
        double angle = segment * 2 * Math.PI / SEGMENTS;
        table[k] = (float) Math.cos(angle) * radius;
        table[k + 1] = (float) Math.sin(angle) * radius;
        table[k + 2] = radius;
        table[k + 3] = rise;
        table[k + 4] = 0.76f + 0.18f * Math.max(0, (float) (-0.6 * Math.cos(angle) + 0.8 * Math.sin(angle)));
        return k + 5;
    }

    /** Surface and brim; colors already carry the cone's opacity. */
    static void surface(QuadSink sink, float radius, float height, float offset, int top, int rim) {
        for (int k = 0; k < SURFACE.length; k += 5) {
            int color = darken(Argb.mix(top, rim, SURFACE[k + 2]), SURFACE[k + 4]);
            sink.vertex(SURFACE[k] * radius, -0.5f - offset - SURFACE[k + 3] * height, SURFACE[k + 1] * radius, 0, 0,
                    color);
        }
        int brim = darken(rim, 0.58f);
        for (int k = 0; k < BRIM.length; k += 5) {
            sink.vertex(BRIM[k] * radius, -0.5f - offset - BRIM[k + 3] * height, BRIM[k + 1] * radius, 0, 0, brim);
        }
    }

    /** A faint wide glow and a bright thin line along the rim, drawn additively. */
    static void outline(QuadSink sink, float radius, float offset, int rim) {
        ring(sink, radius, offset, 0.014f, Argb.scaleAlpha(rim, 0.22f));
        ring(sink, radius, offset, 0.004f, Argb.mix(rim, rim & 0xFF000000 | 0xFFFFFF, 0.52f));
    }

    private static void ring(QuadSink sink, float radius, float offset, float halfWidth, int color) {
        float y = -0.503f - offset;
        for (int i = 0; i < SEGMENTS; i++) {
            float c0 = (float) Math.cos(i * 2 * Math.PI / SEGMENTS);
            float s0 = (float) Math.sin(i * 2 * Math.PI / SEGMENTS);
            float c1 = (float) Math.cos((i + 1) * 2 * Math.PI / SEGMENTS);
            float s1 = (float) Math.sin((i + 1) * 2 * Math.PI / SEGMENTS);
            sink.vertex(c0 * (radius - halfWidth), y, s0 * (radius - halfWidth), 0, 0, color);
            sink.vertex(c0 * (radius + halfWidth), y, s0 * (radius + halfWidth), 0, 0, color);
            sink.vertex(c1 * (radius + halfWidth), y, s1 * (radius + halfWidth), 0, 0, color);
            sink.vertex(c1 * (radius - halfWidth), y, s1 * (radius - halfWidth), 0, 0, color);
        }
    }

    /** Scales red, green and blue, keeping alpha. */
    static int darken(int argb, float factor) {
        return argb & 0xFF000000 | (int) ((argb >> 16 & 0xFF) * factor) << 16 | (int) ((argb >> 8 & 0xFF) * factor) << 8
                | (int) ((argb & 0xFF) * factor);
    }
}
