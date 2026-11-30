package cc.recte.module.impl.overlay;

/** Panel icons after Lucide's: 2-unit round strokes on a 24-unit grid, scaled to the icon's size. */
final class HudIcons {
    interface Icon {
        void draw(HudCanvas canvas, float x, float y, float size, int argb);
    }

    private HudIcons() {
    }

    /** Lucide's "keyboard": a rounded frame, two rows of key dots and a space bar. */
    static void keyboard(HudCanvas canvas, float x, float y, float size, int argb) {
        Grid grid = new Grid(canvas, x, y, size, argb);
        grid.frame(2, 4, 20, 16);
        for (int key = 0; key < 4; key++) {
            grid.dot(6 + 4 * key, 8);
        }
        for (int key = 0; key < 3; key++) {
            grid.dot(8 + 4 * key, 12);
        }
        grid.line(7, 16, 17, 16);
    }

    /** Lucide's "flask-conical": a narrow neck widening to a flat base, with a fill line. */
    static void flaskConical(HudCanvas canvas, float x, float y, float size, int argb) {
        Grid grid = new Grid(canvas, x, y, size, argb);
        grid.path(10, 2, 10, 9.5f, 9.8f, 10.4f, 4.7f, 20.55f, 5.6f, 22, 18.4f, 22, 19.3f, 20.55f, 14.2f, 10.4f,
                14, 9.5f, 14, 2);
        grid.line(8.5f, 2, 15.5f, 2);
        grid.line(7, 16, 17, 16);
    }

    /** Lucide's "gauge": two thirds of a dial and a needle pointing up and right. */
    static void gauge(HudCanvas canvas, float x, float y, float size, int argb) {
        Grid grid = new Grid(canvas, x, y, size, argb);
        int pieces = 12;
        for (int i = 0; i < pieces; i++) {
            double from = Math.toRadians(150 + 240.0 * i / pieces);
            double to = Math.toRadians(150 + 240.0 * (i + 1) / pieces);
            grid.line(12 + 10 * (float) Math.cos(from), 14 + 10 * (float) Math.sin(from),
                    12 + 10 * (float) Math.cos(to), 14 + 10 * (float) Math.sin(to));
        }
        grid.line(12, 14, 16, 10);
    }

    /** Lucide's "panels-top-left": a rounded square split into a top bar and a left column. */
    static void panelsTopLeft(HudCanvas canvas, float x, float y, float size, int argb) {
        Grid grid = new Grid(canvas, x, y, size, argb);
        grid.frame(3, 3, 18, 18);
        grid.line(3, 9, 21, 9);
        grid.line(9, 21, 9, 9);
    }

    /** Lucide's "triangle-alert": a rounded warning triangle around an exclamation mark. */
    static void triangleAlert(HudCanvas canvas, float x, float y, float size, int argb) {
        Grid grid = new Grid(canvas, x, y, size, argb);
        grid.path(21.73f, 18, 13.73f, 4, 12, 3, 10.27f, 4, 2.27f, 18, 2.3f, 19.9f, 4, 21, 20, 21, 21.7f, 19.9f,
                21.73f, 18);
        grid.line(12, 9, 12, 13);
        grid.dot(12, 17);
    }

    /** Draws in the icon's 24-unit grid. */
    private static final class Grid {
        private final HudCanvas canvas;
        private final float x;
        private final float y;
        private final float unit;
        private final int argb;

        Grid(HudCanvas canvas, float x, float y, float size, int argb) {
            this.canvas = canvas;
            this.x = x;
            this.y = y;
            this.unit = size / 24;
            this.argb = argb;
        }

        void line(float x1, float y1, float x2, float y2) {
            canvas.line(x + x1 * unit, y + y1 * unit, x + x2 * unit, y + y2 * unit, 2 * unit, argb);
        }

        /** Lines through the points, given as x, y pairs. */
        void path(float... points) {
            for (int i = 2; i < points.length; i += 2) {
                line(points[i - 2], points[i - 1], points[i], points[i + 1]);
            }
        }

        void dot(float centerX, float centerY) {
            canvas.roundedRect(x + (centerX - 1) * unit, y + (centerY - 1) * unit, 2 * unit, 2 * unit, unit, argb);
        }

        /** The stroke of a rectangle with 2-unit corners, centered on its edges like an SVG stroke. */
        void frame(float left, float top, float width, float height) {
            canvas.outline(x + (left - 1) * unit, y + (top - 1) * unit, (width + 2) * unit, (height + 2) * unit,
                    3 * unit, 2 * unit, argb);
        }
    }
}
