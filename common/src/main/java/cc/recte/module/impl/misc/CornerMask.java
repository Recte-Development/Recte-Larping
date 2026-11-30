package cc.recte.module.impl.misc;

import java.util.HashMap;
import java.util.Map;

/**
 * The top left quarter of a rounded corner as white pixels whose alpha is the shape's coverage, made at the size it
 * is drawn on screen so it needs no filtering. Masks are cached, so versions can key their textures by the instance.
 * Use from the client thread only.
 */
public final class CornerMask {
    private static final int SAMPLES = 4;
    private static final int MAX_RADIUS = 256;
    private static final Map<Long, CornerMask> CACHE = new HashMap<Long, CornerMask>();

    private final int size;
    private final int[] argb;

    private CornerMask(int size, int[] argb) {
        this.size = size;
        this.argb = argb;
    }

    /** A quarter disc of the radius in pixels, its center at the bottom right corner of the mask. */
    public static CornerMask disc(int radius) {
        return of(radius, radius);
    }

    /** The outer thickness pixels of {@link #disc}. */
    public static CornerMask ring(int radius, int thickness) {
        return of(radius, Math.max(1, Math.min(thickness, radius)));
    }

    private static CornerMask of(int radius, int thickness) {
        int r = Math.max(1, Math.min(MAX_RADIUS, radius));
        long key = (long) r << 32 | thickness;
        CornerMask mask = CACHE.get(key);
        if (mask == null) {
            mask = new CornerMask(r, coverage(r, Math.min(thickness, r)));
            CACHE.put(key, mask);
        }
        return mask;
    }

    private static int[] coverage(int radius, int thickness) {
        double outer = (double) radius * radius;
        double innerRadius = radius - thickness;
        double inner = innerRadius * innerRadius;
        int[] pixels = new int[radius * radius];
        for (int y = 0; y < radius; y++) {
            for (int x = 0; x < radius; x++) {
                int inside = 0;
                for (int sy = 0; sy < SAMPLES; sy++) {
                    double dy = radius - (y + (sy + 0.5) / SAMPLES);
                    for (int sx = 0; sx < SAMPLES; sx++) {
                        double dx = radius - (x + (sx + 0.5) / SAMPLES);
                        double distance = dx * dx + dy * dy;
                        if (distance <= outer && distance >= inner) {
                            inside++;
                        }
                    }
                }
                int alpha = Math.round(255f * inside / (SAMPLES * SAMPLES));
                pixels[y * radius + x] = alpha << 24 | 0xFFFFFF;
            }
        }
        return pixels;
    }

    /** Width and height in pixels. */
    public int size() {
        return size;
    }

    /** Row-major ARGB pixels, shared by every user: do not modify. */
    public int[] argb() {
        return argb;
    }
}
