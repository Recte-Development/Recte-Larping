package cc.recte.module.impl.cosmetic;

/**
 * A golden halo above the head, tilted 8 degrees with its front raised: a thin torus, a glowing band that faces the
 * viewer and a ring of soft sparkles, all pulsing with a shimmer that travels around the ring. Its shape follows the
 * Lyrics Cord mod by polishtraps85 (MIT); see assets/recte/cosmetics/hats/NOTICE.txt.
 */
final class HaloHat {
    private static final int WHITE = 0xFFFBE8;
    private static final int LIGHT = 0xFFD06A;
    private static final int GOLD = 0xFFCF55;
    private static final int DEEP = 0xFFB22E;
    private static final int ORANGE = 0xFF8F1C;
    private static final int SEGMENTS = 96;
    private static final int TUBE_SIDES = 10;
    private static final float[] BAND_OFFSETS = {0, 0.012f, 0.026f, 0.046f};
    private static final float[] BAND_FADE = {0.62f, 0.36f, 0.12f, 0};
    private static final float[] DISK_RINGS = {0, 0.22f, 0.48f, 0.75f, 1};
    private static final float[] DISK_FADE = {1, 0.72f, 0.32f, 0.08f, 0};
    /** The glow stands in for a bloom pass: a dimmer copy with a band about 2.5 times as wide. */
    static final float GLOW_STRENGTH = 0.55f;
    static final float GLOW_SPREAD = 2.5f;

    /** Ring centre line and its tangent in hat-local blocks (y up), 97 points closing the loop. */
    private static final float[] RING = new float[(SEGMENTS + 1) * 3];
    private static final float[] TANGENT = new float[(SEGMENTS + 1) * 3];
    private static final float[] TUBE = new float[(SEGMENTS + 1) * (TUBE_SIDES + 1) * 3];
    private static final int[] TUBE_RGB = new int[(SEGMENTS + 1) * (TUBE_SIDES + 1)];
    private static final float[] COS12 = new float[13];
    private static final float[] SIN12 = new float[13];

    static {
        float tilt = (float) Math.tan(Math.toRadians(8));
        for (int i = 0; i <= SEGMENTS; i++) {
            float a = (float) (i * 2 * Math.PI / SEGMENTS);
            float sa = (float) Math.sin(a);
            float ca = (float) -Math.cos(a);
            RING[i * 3] = 0.262f * sa;
            RING[i * 3 + 1] = 0.155f - 0.262f * ca * tilt;
            RING[i * 3 + 2] = 0.262f * ca + 0.012f;
            float tx = (float) Math.cos(a);
            float ty = (float) -Math.sin(a) * tilt;
            float tz = (float) Math.sin(a);
            float tl = (float) Math.sqrt(tx * tx + ty * ty + tz * tz);
            TANGENT[i * 3] = tx / tl;
            TANGENT[i * 3 + 1] = ty / tl;
            TANGENT[i * 3 + 2] = tz / tl;
            for (int j = 0; j <= TUBE_SIDES; j++) {
                float b = (float) (j * 2 * Math.PI / TUBE_SIDES);
                float r = (float) Math.cos(b) * 0.0115f;
                float v = (float) Math.sin(b) * 0.0115f;
                int k = i * (TUBE_SIDES + 1) + j;
                TUBE[k * 3] = RING[i * 3] + sa * r;
                TUBE[k * 3 + 1] = RING[i * 3 + 1] + v;
                TUBE[k * 3 + 2] = RING[i * 3 + 2] + ca * r;
                // Brightest on top.
                TUBE_RGB[k] = Argb.mix(LIGHT, WHITE, 0.5f + 0.5f * (float) Math.sin(b));
            }
        }
        for (int k = 0; k <= 12; k++) {
            COS12[k] = (float) Math.cos(k * 2 * Math.PI / 12);
            SIN12[k] = (float) Math.sin(k * 2 * Math.PI / 12);
        }
    }

    private HaloHat() {
    }

    /** The torus, opaque when opacity reaches 0.995 and blended below that. */
    static void torus(QuadSink sink, float size, float opacity, float alphaScale) {
        int alpha = (int) (Math.max(0f, Math.min(1f, opacity * alphaScale)) * 255) << 24;
        for (int i = 0; i < SEGMENTS; i++) {
            for (int j = 0; j < TUBE_SIDES; j++) {
                tubeVertex(sink, size, i, j, alpha);
                tubeVertex(sink, size, i + 1, j, alpha);
                tubeVertex(sink, size, i + 1, j + 1, alpha);
                tubeVertex(sink, size, i, j + 1, alpha);
            }
        }
    }

    /** Soft disks along the ring, facing the viewer; blended. */
    static void sparkles(QuadSink sink, float size, float strength, float seconds, float[] viewer) {
        float cx = 0;
        float cy = -0.5f - 0.155f * size;
        float cz = 0.012f * size;
        float vx = viewer[0] - cx;
        float vy = viewer[1] - cy;
        float vz = viewer[2] - cz;
        float vl = (float) Math.sqrt(vx * vx + vy * vy + vz * vz);
        if (vl < 1e-5f) {
            return;
        }
        vx /= vl;
        vy /= vl;
        vz /= vl;
        float rx = -vz;
        float rz = vx;
        float rl = (float) Math.sqrt(rx * rx + rz * rz);
        if (rl < 1e-4f) {
            rx = 1;
            rz = 0;
        } else {
            rx /= rl;
            rz /= rl;
        }
        float ux = -vy * rz;
        float uy = vz * rx - vx * rz;
        float uz = vy * rx;
        float[] p = new float[3];
        for (int j = 0; j < 48; j++) {
            int i = 2 * j;
            point(i, size, p);
            float shimmer = strength * shimmer(i, seconds);
            disk(sink, p, rx, rz, ux, uy, uz, 0.15f * size, 0.085f * shimmer, DEEP, ORANGE);
            disk(sink, p, rx, rz, ux, uy, uz, 0.0675f * size, 0.2f * shimmer, GOLD, DEEP);
        }
    }

    /** The glowing band, three fading strips on each side of the ring, turned toward the viewer; additive. */
    static void band(QuadSink sink, float size, float strength, float spread, float seconds, float[] viewer) {
        float[] sides = new float[(SEGMENTS + 1) * 3];
        float[] p = new float[3];
        for (int i = 0; i <= SEGMENTS; i++) {
            point(i, size, p);
            float tx = TANGENT[i * 3];
            float ty = -TANGENT[i * 3 + 1];
            float tz = TANGENT[i * 3 + 2];
            float vx = viewer[0] - p[0];
            float vy = viewer[1] - p[1];
            float vz = viewer[2] - p[2];
            float sx = ty * vz - tz * vy;
            float sy = tz * vx - tx * vz;
            float sz = tx * vy - ty * vx;
            float sl = (float) Math.sqrt(sx * sx + sy * sy + sz * sz);
            if (sl < 1e-6f) {
                sides[i * 3 + 1] = 1;
            } else {
                sides[i * 3] = sx / sl;
                sides[i * 3 + 1] = sy / sl;
                sides[i * 3 + 2] = sz / sl;
            }
        }
        float[] q = new float[3];
        for (int i = 0; i < SEGMENTS; i++) {
            float dot = sides[i * 3] * sides[i * 3 + 3] + sides[i * 3 + 1] * sides[i * 3 + 4]
                    + sides[i * 3 + 2] * sides[i * 3 + 5];
            float flip = dot < 0 ? -1 : 1;
            float a = strength * shimmer(i, seconds);
            point(i, size, p);
            point(i + 1, size, q);
            for (int k = 0; k < 3; k++) {
                float inner = BAND_OFFSETS[k] * size * spread;
                float outer = BAND_OFFSETS[k + 1] * size * spread;
                int innerColor = bandColor(Argb.mix(WHITE, ORANGE, k / 3f), BAND_FADE[k] * a);
                int outerColor = bandColor(Argb.mix(WHITE, ORANGE, (k + 1) / 3f), BAND_FADE[k + 1] * a);
                for (int side = -1; side <= 1; side += 2) {
                    offset(sink, p, sides, i, side * inner, innerColor);
                    offset(sink, p, sides, i, side * outer, outerColor);
                    offset(sink, q, sides, i + 1, side * outer * flip, outerColor);
                    offset(sink, q, sides, i + 1, side * inner * flip, innerColor);
                }
            }
        }
    }

    /** The halo's light: 7% breathing at 1.5 rad/s. */
    static float pulse(float seconds) {
        return 1 + 0.07f * (float) Math.sin(1.5f * seconds);
    }

    /** A brightness wave travelling around the ring. */
    private static float shimmer(int i, float seconds) {
        float a = (float) (i * 2 * Math.PI / SEGMENTS);
        return 1 + 0.2f * (float) Math.sin(3 * a - 0.9f * seconds) * (float) Math.sin(2 * a + 0.55f * seconds);
    }

    private static void tubeVertex(QuadSink sink, float size, int i, int j, int alpha) {
        int k = i * (TUBE_SIDES + 1) + j;
        sink.vertex(TUBE[k * 3] * size, -0.5f - TUBE[k * 3 + 1] * size, TUBE[k * 3 + 2] * size, 0, 0,
                alpha | TUBE_RGB[k] & 0xFFFFFF);
    }

    /** A ring point in head-part space. */
    private static void point(int i, float size, float[] out) {
        out[0] = RING[i * 3] * size;
        out[1] = -0.5f - RING[i * 3 + 1] * size;
        out[2] = RING[i * 3 + 2] * size;
    }

    private static void offset(QuadSink sink, float[] p, float[] sides, int i, float distance, int color) {
        sink.vertex(p[0] + sides[i * 3] * distance, p[1] + sides[i * 3 + 1] * distance,
                p[2] + sides[i * 3 + 2] * distance, 0, 0, color);
    }

    private static void disk(QuadSink sink, float[] p, float rx, float rz, float ux, float uy, float uz, float radius,
                             float alpha, int inner, int outer) {
        for (int k = 0; k < 4; k++) {
            for (int q = 0; q < 12; q++) {
                diskVertex(sink, p, rx, rz, ux, uy, uz, radius, alpha, inner, outer, k, q);
                diskVertex(sink, p, rx, rz, ux, uy, uz, radius, alpha, inner, outer, k + 1, q);
                diskVertex(sink, p, rx, rz, ux, uy, uz, radius, alpha, inner, outer, k + 1, q + 1);
                diskVertex(sink, p, rx, rz, ux, uy, uz, radius, alpha, inner, outer, k, q + 1);
            }
        }
    }

    private static void diskVertex(QuadSink sink, float[] p, float rx, float rz, float ux, float uy, float uz,
                                   float radius, float alpha, int inner, int outer, int ring, int step) {
        float across = COS12[step] * DISK_RINGS[ring] * radius;
        float up = SIN12[step] * DISK_RINGS[ring] * radius;
        sink.vertex(p[0] + rx * across + ux * up, p[1] + uy * up, p[2] + rz * across + uz * up, 0, 0,
                bandColor(Argb.mix(inner, outer, DISK_RINGS[ring]), alpha * DISK_FADE[ring]));
    }

    private static int bandColor(int rgb, float alpha) {
        return Math.max(0, Math.min(255, (int) (alpha * 255))) << 24 | rgb & 0xFFFFFF;
    }
}
