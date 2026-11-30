package cc.recte.gui.render;

import cc.recte.platform.FontRole;

/**
 * Small line icons standing in for the reference's Lucide glyph textures, drawn from flat primitives in a
 * {@code size} by {@code size} box at (x, y).
 */
public final class Icons {
    private Icons() {
    }

    public static void eye(Canvas canvas, float x, float y, float size, int argb) {
        canvas.roundedOutline(x, y + size * 0.2f, size, size * 0.6f, size * 0.3f, size / 12f, argb);
        canvas.circle(x + size / 2f, y + size / 2f, size * 0.16f, argb);
    }

    /** An upright paintbrush: handle, ferrule and bristles. */
    public static void paintbrush(Canvas canvas, float x, float y, float size, int argb) {
        float center = x + size / 2f;
        float stroke = size / 12f;
        canvas.roundedRect(center - stroke, y, stroke * 2f, size * 0.46f, stroke, argb);
        canvas.rect(center - size * 0.2f, y + size * 0.5f, size * 0.4f, stroke * 1.2f, argb);
        canvas.roundedOutline(center - size * 0.25f, y + size * 0.6f, size * 0.5f, size * 0.4f, size * 0.2f, stroke,
                argb);
    }

    public static void search(Canvas canvas, float x, float y, float size, int argb) {
        float lens = size * 0.72f;
        float stroke = size / 12f;
        canvas.roundedOutline(x, y, lens, lens, lens / 2f, stroke * 1.2f, argb);
        diagonal(canvas, x + lens * 0.82f, y + lens * 0.82f, size - lens * 0.82f, stroke * 1.4f, argb);
    }

    /** A multiplication sign centered in the box, as on close and clear buttons. */
    public static void cross(Canvas canvas, float x, float y, float size, int argb) {
        String cross = "\u00D7";
        canvas.text(FontRole.UI_TITLE, cross, x + (size - canvas.width(FontRole.UI_TITLE, cross)) / 2f,
                y + (size - canvas.lineHeight(FontRole.UI_TITLE)) / 2f, argb);
    }

    /** A small filled triangle pointing down, or up when {@code up}. */
    public static void chevron(Canvas canvas, float x, float y, float size, boolean up, int argb) {
        int rows = 3;
        float rowHeight = size / 2f / rows;
        for (int row = 0; row < rows; row++) {
            float width = size * (rows - row) / rows;
            float rowY = up ? y + size / 2f - (row + 1) * rowHeight : y + size / 4f + row * rowHeight;
            canvas.rect(x + (size - width) / 2f, rowY, width, rowHeight, argb);
        }
    }

    /** A stroke from the top-left to the bottom-right corner of a {@code size} box, as overlapping squares. */
    private static void diagonal(Canvas canvas, float x, float y, float size, float stroke, int argb) {
        int steps = Math.max(2, Math.round(size / stroke * 2f));
        float travel = size - stroke;
        for (int i = 0; i <= steps; i++) {
            float along = travel * i / steps;
            canvas.rect(x + along, y + along, stroke, stroke, argb);
        }
    }
}
