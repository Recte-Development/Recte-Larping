package cc.recte.module.impl.anim;

/**
 * One wedge of the emote wheel, pointing up from the wheel's center: a ring sector of 45 degrees between radius 54
 * and 142 GUI pixels, 2 pixels short of each side so neighbors keep a gap. Its texture stacks three white masks to
 * tint when drawn, top to bottom: the fill, a 1.1 pixel rim, and a band along the outer edge that marks the
 * selection. Each mask covers {@link #WIDTH} by {@link #HEIGHT} GUI pixels from ({@link #LEFT}, {@link #TOP}).
 */
final class WheelWedge {
    static final int FILL = 0;
    static final int RIM = 1;
    static final int SELECTION = 2;
    static final int LAYERS = 3;
    /** Where the slot icons sit, the radius the wedge scales and slides around. */
    static final float ICON_RADIUS = 98f;

    private static final double INNER = 54.0;
    private static final double OUTER = 142.0;
    private static final double GAP = 2.0;
    private static final double SIN = Math.sin(Math.PI / 8);
    private static final double COS = Math.cos(Math.PI / 8);
    // The smallest whole-pixel box around the sector, with a transparent pixel beyond the outer arc.
    static final int LEFT = -(int) Math.ceil(OUTER * SIN) - 1;
    static final int TOP = -(int) OUTER - 1;
    static final int WIDTH = -2 * LEFT;
    static final int HEIGHT = -TOP - (int) Math.floor(INNER * COS - GAP);

    private WheelWedge() {
    }

    /** Row-major ARGB of the three masks at a resolution of {@code density} texture pixels per GUI pixel. */
    static int[] pixels(int density) {
        int width = WIDTH * density;
        int layer = width * HEIGHT * density;
        int[] argb = new int[layer * LAYERS];
        for (int row = 0; row < HEIGHT * density; row++) {
            for (int column = 0; column < width; column++) {
                double x = LEFT + (column + 0.5) / density;
                double y = TOP + (row + 0.5) / density;
                double inside = distanceInside(x, y);
                double fill = coverage(inside, density);
                double rim = Math.max(0.0, fill - coverage(inside - 1.1, density));
                double band = Math.min(fill, coverage(Math.hypot(x, y) - (OUTER - 3.5), density));
                int index = row * width + column;
                argb[index] = white(fill);
                argb[layer + index] = white(rim);
                argb[2 * layer + index] = white(band);
            }
        }
        return argb;
    }

    /** Distance from the wedge's edge in GUI pixels, positive inside. */
    static double distanceInside(double x, double y) {
        double radius = Math.hypot(x, y);
        double ring = Math.min(radius - INNER, OUTER - radius);
        double sides = Math.min(-x * COS - y * SIN, x * COS - y * SIN) - GAP;
        return Math.min(ring, sides);
    }

    /** Anti-aliased coverage of a pixel whose center lies that far inside an edge. */
    private static double coverage(double distanceInside, int density) {
        return Math.max(0.0, Math.min(1.0, distanceInside * density + 0.5));
    }

    private static int white(double alpha) {
        return (int) Math.round(alpha * 255) << 24 | 0xFFFFFF;
    }
}
