package cc.recte.module.impl.cosmetic;

import cc.recte.theme.Colors;

/**
 * The four headbands: a cloth band around the forehead knotted at the back, with two tails that the wearer's motion
 * swings ({@link HeadbandTails}). The reference's band drawer is in none of its builds, so this geometry is Recte's
 * own, built on what the reference does give: the knot behind the head, the tails, and the designs' settings. In
 * head-part space; untextured.
 */
final class HeadbandHat {
    /** How far the band stands from the head's centre line: just over the skin's hat layer. */
    static final float REACH = 0.29f;
    private static final float TOP = -0.405f;
    private static final float BOTTOM = -0.315f;
    private static final float CORNER = 0.025f;
    private static final int[] RAINBOW = {0xFFE53935, 0xFFFB8C00, 0xFFFDD835, 0xFF43A047, 0xFF1E88E5, 0xFF8E24AA};

    private HeadbandHat() {
    }

    enum Design {
        KARATE, NINJA, FLAME, RAINBOW
    }

    /** The opaque cloth, emblem, plate and tails. */
    static void emitCloth(QuadSink sink, Design design, int cloth, int accent, boolean emblem, boolean shift,
            float[][][] tails, float lit, float time) {
        float[] path = loop();
        int segments = path.length / 4;
        int stripes = design == Design.RAINBOW ? RAINBOW.length : 1;
        for (int stripe = 0; stripe < stripes; stripe++) {
            float top = TOP + (BOTTOM - TOP) * stripe / stripes;
            float bottom = TOP + (BOTTOM - TOP) * (stripe + 1) / stripes;
            int color = design == Design.RAINBOW ? rainbow(stripe, shift, time) : cloth;
            for (int i = 0; i < segments; i++) {
                float x0 = path[i * 4];
                float z0 = path[i * 4 + 1];
                float x1 = path[(i + 1) % segments * 4];
                float z1 = path[(i + 1) % segments * 4 + 1];
                int shaded = shade(color, path[i * 4 + 2], 0, path[i * 4 + 3], lit);
                quad(sink, x0, top, z0, x1, top, z1, x1, bottom, z1, x0, bottom, z0, shaded);
            }
        }
        int edge = design == Design.RAINBOW ? rainbow(0, shift, time) : cloth;
        int lower = design == Design.RAINBOW ? rainbow(RAINBOW.length - 1, shift, time) : cloth;
        for (int i = 0; i < segments; i++) {
            float x0 = path[i * 4];
            float z0 = path[i * 4 + 1];
            float x1 = path[(i + 1) % segments * 4];
            float z1 = path[(i + 1) % segments * 4 + 1];
            float in = 0.25f / REACH;
            quad(sink, x0, TOP, z0, x0 * in, TOP, z0 * in, x1 * in, TOP, z1 * in, x1, TOP, z1,
                    shade(edge, 0, 1, 0, lit));
            quad(sink, x0, BOTTOM, z0, x1, BOTTOM, z1, x1 * in, BOTTOM, z1 * in, x0 * in, BOTTOM, z0 * in,
                    shade(lower, 0, -1, 0, lit));
        }
        int knot = Argb.mix(design == Design.RAINBOW ? rainbow(2, shift, time) : cloth, 0xFF000000, 0.12f);
        box(sink, 0, -0.357f, REACH + 0.012f, 0.03f, 0.035f, 0.018f, knot, lit);
        if (design == Design.KARATE && emblem) {
            disc(sink, 0, (TOP + BOTTOM) / 2, -REACH - 0.002f, 0.034f, shade(accent, 0, 0, -1, lit));
        } else if (design == Design.NINJA) {
            float z = -REACH - 0.004f;
            int rim = shade(Argb.mix(accent, 0xFF000000, 0.35f), 0, 0, -1, lit);
            quad(sink, -0.125f, TOP - 0.006f, z, 0.125f, TOP - 0.006f, z, 0.125f, BOTTOM + 0.006f, z,
                    -0.125f, BOTTOM + 0.006f, z, rim);
            int face = shade(accent, 0, 0, -1, lit);
            quad(sink, -0.112f, TOP + 0.007f, z - 0.002f, 0.112f, TOP + 0.007f, z - 0.002f,
                    0.112f, BOTTOM - 0.007f, z - 0.002f, -0.112f, BOTTOM - 0.007f, z - 0.002f, face);
            int groove = shade(Argb.mix(accent, 0xFF000000, 0.5f), 0, 0, -1, lit);
            float middle = (TOP + BOTTOM) / 2;
            quad(sink, -0.09f, middle - 0.004f, z - 0.003f, 0.09f, middle - 0.004f, z - 0.003f,
                    0.09f, middle + 0.004f, z - 0.003f, -0.09f, middle + 0.004f, z - 0.003f, groove);
        }
        for (int k = 0; k < 2; k++) {
            ribbon(sink, tails[k], design, cloth, shift, lit, time);
        }
    }

    /** The flame headband's fire: tongues licking up from the band's top edge all around, drawn blended. */
    static void emitFlames(QuadSink sink, int outer, int tipColor, float lit, float time) {
        float inner = REACH - CORNER;
        for (int i = 0; i < 24; i++) {
            int side = i / 6;
            float nx = side == 1 ? 1 : side == 3 ? -1 : 0;
            float nz = side == 0 ? -1 : side == 2 ? 1 : 0;
            float tx = -nz;
            float tz = nx;
            float along = ((i % 6 + 0.5f) / 6 * 2 - 1) * inner;
            float x = nx * REACH + tx * along;
            float z = nz * REACH + tz * along;
            double flicker = Math.sin(time * 9 + i * 1.7) * 0.5 + Math.sin(time * 14.3 + i * 0.9) * 0.3;
            float height = (float) (0.055 + 0.025 * flicker);
            float width = 0.03f;
            float sway = (float) Math.sin(time * 6 + i) * 0.012f;
            float bx = x + nx * 0.004f;
            float bz = z + nz * 0.004f;
            int base = scaleRgb(Argb.withAlpha(outer, 0xE0), lit);
            int tip = Argb.withAlpha(scaleRgb(tipColor, lit), 0);
            sink.vertex(bx - tx * width, TOP + 0.01f, bz - tz * width, 0, 0, base);
            sink.vertex(bx + tx * width, TOP + 0.01f, bz + tz * width, 0, 0, base);
            sink.vertex(bx + tx * sway, TOP - height, bz + tz * sway, 0, 0, tip);
            sink.vertex(bx + tx * sway, TOP - height, bz + tz * sway, 0, 0, tip);
            float core = width * 0.5f;
            int hot = scaleRgb(Argb.withAlpha(tipColor, 0xF0), lit);
            int hotTip = Argb.withAlpha(scaleRgb(Argb.mix(tipColor, 0xFFFFFFFF, 0.5f), lit), 0);
            sink.vertex(bx - tx * core + nx * 0.002f, TOP + 0.008f, bz - tz * core + nz * 0.002f, 0, 0, hot);
            sink.vertex(bx + tx * core + nx * 0.002f, TOP + 0.008f, bz + tz * core + nz * 0.002f, 0, 0, hot);
            sink.vertex(bx + tx * sway * 0.6f + nx * 0.002f, TOP - height * 0.55f,
                    bz + tz * sway * 0.6f + nz * 0.002f, 0, 0, hotTip);
            sink.vertex(bx + tx * sway * 0.6f + nx * 0.002f, TOP - height * 0.55f,
                    bz + tz * sway * 0.6f + nz * 0.002f, 0, 0, hotTip);
        }
    }

    /** A tail as a ribbon through its nine points, narrowing toward the end and turned to face back. */
    private static void ribbon(QuadSink sink, float[][] points, Design design, int cloth, boolean shift, float lit,
            float time) {
        for (int i = 0; i + 1 < points.length; i++) {
            float[] a = points[i];
            float[] b = points[i + 1];
            float[] wa = across(points, i);
            float[] wb = across(points, i + 1);
            float halfA = 0.03f - 0.01f * i / 8;
            float halfB = 0.03f - 0.01f * (i + 1) / 8;
            int color = design == Design.RAINBOW ? rainbow(i % RAINBOW.length, shift, time) : cloth;
            int shaded = scaleRgb(color, (0.8f + 0.2f * (i % 2)) * lit);
            quad(sink, a[0] - wa[0] * halfA, a[1] - wa[1] * halfA, a[2] - wa[2] * halfA,
                    a[0] + wa[0] * halfA, a[1] + wa[1] * halfA, a[2] + wa[2] * halfA,
                    b[0] + wb[0] * halfB, b[1] + wb[1] * halfB, b[2] + wb[2] * halfB,
                    b[0] - wb[0] * halfB, b[1] - wb[1] * halfB, b[2] - wb[2] * halfB, shaded);
        }
    }

    /** The head's sideways axis with the tail's own direction at point i taken out, so the ribbon lies flat. */
    private static float[] across(float[][] points, int i) {
        float[] from = points[Math.max(0, i - 1)];
        float[] to = points[Math.min(points.length - 1, i + 1)];
        float dx = to[0] - from[0];
        float dy = to[1] - from[1];
        float dz = to[2] - from[2];
        float length = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (length < 1e-6f) {
            return new float[] {1, 0, 0};
        }
        dx /= length;
        dy /= length;
        dz /= length;
        float wx = 1 - dx * dx;
        float wy = -dx * dy;
        float wz = -dx * dz;
        float w = (float) Math.sqrt(wx * wx + wy * wy + wz * wz);
        return w < 1e-6f ? new float[] {0, 0, 1} : new float[] {wx / w, wy / w, wz / w};
    }

    /**
     * The band's outline around the head, from the forehead toward the wearer's left and round the back: x, z and
     * the outward normal per point, corners rounded.
     */
    private static float[] loop() {
        int perCorner = 4;
        float[] path = new float[4 * 4 * (perCorner + 1)];
        int n = 0;
        float inner = REACH - CORNER;
        for (int corner = 0; corner < 4; corner++) {
            float cx = corner < 2 ? inner : -inner;
            float cz = corner == 1 || corner == 2 ? inner : -inner;
            double start = -Math.PI / 2 + corner * Math.PI / 2;
            for (int step = 0; step <= perCorner; step++) {
                double angle = start + Math.PI / 2 * step / perCorner;
                float nx = (float) Math.cos(angle);
                float nz = (float) Math.sin(angle);
                path[n++] = cx + nx * CORNER;
                path[n++] = cz + nz * CORNER;
                path[n++] = nx;
                path[n++] = nz;
            }
        }
        return path;
    }

    private static int rainbow(int stripe, boolean shift, float time) {
        if (!shift) {
            return RAINBOW[stripe];
        }
        return Colors.hsb((stripe / (float) RAINBOW.length + time * 0.15f) % 1f, 0.82f, 0.95f);
    }

    /** Light from the surface normal in head-top space (y up), as the kippah is lit. */
    private static int shade(int color, float nx, float nyUp, float nz, float lit) {
        float k = 0.66f + 0.3f * Math.max(0, nyUp) + 0.14f * Math.max(0, -0.5f * nx - 0.3f * nz + 0.6f * nyUp);
        return scaleRgb(color, k * lit);
    }

    private static int scaleRgb(int color, float k) {
        return color & 0xFF000000 | Math.min((int) ((color >> 16 & 0xFF) * k), 255) << 16
                | Math.min((int) ((color >> 8 & 0xFF) * k), 255) << 8 | Math.min((int) ((color & 0xFF) * k), 255);
    }

    private static void box(QuadSink sink, float x, float y, float z, float hx, float hy, float hz, int color,
            float lit) {
        int front = shade(color, 0, 0, 1, lit);
        int side = shade(color, 1, 0, 0, lit);
        int top = shade(color, 0, 1, 0, lit);
        quad(sink, x - hx, y - hy, z + hz, x + hx, y - hy, z + hz, x + hx, y + hy, z + hz, x - hx, y + hy, z + hz,
                front);
        quad(sink, x - hx, y - hy, z - hz, x - hx, y - hy, z + hz, x - hx, y + hy, z + hz, x - hx, y + hy, z - hz,
                side);
        quad(sink, x + hx, y - hy, z + hz, x + hx, y - hy, z - hz, x + hx, y + hy, z - hz, x + hx, y + hy, z + hz,
                side);
        quad(sink, x - hx, y - hy, z - hz, x + hx, y - hy, z - hz, x + hx, y - hy, z + hz, x - hx, y - hy, z + hz,
                top);
    }

    private static void disc(QuadSink sink, float x, float y, float z, float radius, int color) {
        for (int i = 0; i < 24; i++) {
            double a0 = i * Math.PI * 2 / 24;
            double a1 = (i + 1) * Math.PI * 2 / 24;
            sink.vertex(x, y, z, 0, 0, color);
            sink.vertex(x + (float) Math.cos(a0) * radius, y + (float) Math.sin(a0) * radius, z, 0, 0, color);
            sink.vertex(x + (float) Math.cos(a1) * radius, y + (float) Math.sin(a1) * radius, z, 0, 0, color);
            sink.vertex(x + (float) Math.cos(a1) * radius, y + (float) Math.sin(a1) * radius, z, 0, 0, color);
        }
    }

    private static void quad(QuadSink sink, float ax, float ay, float az, float bx, float by, float bz, float cx,
            float cy, float cz, float dx, float dy, float dz, int color) {
        sink.vertex(ax, ay, az, 0, 0, color);
        sink.vertex(bx, by, bz, 0, 0, color);
        sink.vertex(cx, cy, cz, 0, 0, color);
        sink.vertex(dx, dy, dz, 0, 0, color);
    }
}
