package cc.recte.module.impl.chams;

/**
 * The SelfVisuals comet sprites, generated: a soft glow and a solid disc, white on transparency, side by side in one
 * texture. Coordinates are inset half a texel so linear filtering never reads the other cell.
 */
public final class CometSprites {
    public static final int CELL = 64;
    public static final int WIDTH = 2 * CELL;
    public static final int HEIGHT = CELL;
    public static final float GLOW_U0 = 0.5f / WIDTH;
    public static final float GLOW_U1 = (CELL - 0.5f) / WIDTH;
    public static final float DISC_U0 = (CELL + 0.5f) / WIDTH;
    public static final float DISC_U1 = (WIDTH - 0.5f) / WIDTH;
    public static final float V0 = 0.5f / HEIGHT;
    public static final float V1 = (HEIGHT - 0.5f) / HEIGHT;
    /** The disc's opaque middle, which gives the trails their flat color. */
    public static final float SOLID_U = 0.75f;
    public static final float SOLID_V = 0.5f;

    private CometSprites() {
    }

    /** Row-major ARGB, {@link #WIDTH} by {@link #HEIGHT}. */
    public static int[] pixels() {
        int[] pixels = new int[WIDTH * HEIGHT];
        float half = CELL / 2f;
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < CELL; x++) {
                float dx = x + 0.5f - half;
                float dy = y + 0.5f - half;
                double r = Math.sqrt(dx * dx + dy * dy) / half;
                pixels[y * WIDTH + x] = white(glow(r));
                pixels[y * WIDTH + CELL + x] = white(disc(r, half));
            }
        }
        return pixels;
    }

    /** Alpha at {@code r}, the distance from the center over half the cell: 1, 0.58 a quarter out, 0.17 halfway. */
    static double glow(double r) {
        if (r >= 1) {
            return 0;
        }
        double edge = Math.max(0, Math.min(1, (r - 0.8) / 0.2));
        return Math.exp(-5.75 * Math.pow(r, 1.7)) * (1 - edge * edge * (3 - 2 * edge));
    }

    /** A disc 0.81 of the half cell across, with an edge one and a half texels wide. */
    static double disc(double r, float halfCell) {
        double edgeTexels = (0.81 - r) * halfCell;
        return Math.max(0, Math.min(1, edgeTexels / 1.5 + 0.5));
    }

    private static int white(double alpha) {
        return (int) Math.round(alpha * 255) << 24 | 0xFFFFFF;
    }
}
