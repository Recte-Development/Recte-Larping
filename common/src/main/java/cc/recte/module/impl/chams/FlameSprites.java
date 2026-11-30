package cc.recte.module.impl.chams;

/** The Flame Hands sprites, generated: white squares whose alpha falls off with the distance from the center. */
public final class FlameSprites {
    public static final int BLOOM_SIZE = 64;
    public static final int GLOW_SIZE = 128;

    private FlameSprites() {
    }

    /** The Bloom render mode's sprite: a soft round puff, 90 % opaque at the center. Row-major ARGB. */
    public static int[] bloom() {
        int[] pixels = new int[BLOOM_SIZE * BLOOM_SIZE];
        for (int i = 0; i < pixels.length; i++) {
            float r = radius(i, BLOOM_SIZE);
            float edge = Math.max(0, 1 - r);
            float smooth = edge * edge * (3 - 2 * edge);
            pixels[i] = white(0.9 * Math.pow(smooth, 1.2));
        }
        return pixels;
    }

    /** The Glow render mode's sprite: a wider disc with a flat, fully opaque core. Row-major ARGB. */
    public static int[] glow() {
        int[] pixels = new int[GLOW_SIZE * GLOW_SIZE];
        for (int i = 0; i < pixels.length; i++) {
            float r = radius(i, GLOW_SIZE);
            pixels[i] = white(r >= 1 ? 0 : Math.min(1, 1.15 * Math.exp(-Math.pow(r / 0.448, 2.6))));
        }
        return pixels;
    }

    /** Distance of a pixel's center from the image center, 1 at the middle of an edge. */
    private static float radius(int index, int size) {
        float half = size / 2f;
        float x = index % size + 0.5f - half;
        float y = index / size + 0.5f - half;
        return (float) Math.sqrt(x * x + y * y) / half;
    }

    private static int white(double alpha) {
        return (int) Math.round(alpha * 255) << 24 | 0xFFFFFF;
    }
}
