package cc.recte.module.impl.overlay;

import cc.recte.theme.Theme;
import java.util.Locale;

/** The player's coordinates in a pill. */
public final class InfoPanel {
    private static final int HEIGHT = 27;
    private static final float TEXT_SIZE = 15;
    private static final String LABEL = "XYZ";
    /** Shown in the editor without a player. */
    public static final String SAMPLE = "128.0, 64.0, -32.0";

    private InfoPanel() {
    }

    public static String coordinates(double x, double y, double z) {
        return String.format(Locale.ROOT, "%.1f, %.1f, %.1f", x, y, z);
    }

    public static void draw(HudCanvas canvas, String coordinates) {
        int width = 12 + canvas.textWidth(LABEL + " " + coordinates, TEXT_SIZE);
        canvas.place(HudElement.INFO, width, HEIGHT);
        canvas.panel(0, 0, width, HEIGHT, 8, HudCanvas.TILE);
        canvas.text(LABEL, 6, 0, HEIGHT, TEXT_SIZE, Theme.accent());
        canvas.text(" " + coordinates, 6 + canvas.textWidth(LABEL, TEXT_SIZE), 0, HEIGHT, TEXT_SIZE, HudCanvas.WHITE);
    }
}
