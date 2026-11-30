package cc.recte.gui.menu;

import cc.recte.Recte;
import cc.recte.gui.render.Canvas;
import cc.recte.module.impl.MenuBackground;
import cc.recte.platform.Texture;
import cc.recte.theme.Colors;

/**
 * The reference's menu background: a near-black fill, the Menu Background module's image if it has one, a band
 * of six lit monochrome folds waving down each side, and the logo drifting and turning down through the bands in
 * up to eighteen faint copies. The reference draws each fold as one smooth polygon strip; here each of its 96
 * slices is a few horizontal gradients with a soft outer edge.
 */
public final class MenuBackdrop {
    private static final int BASE = 0xFF090909;
    private static final int LAYERS = 6;
    private static final int SLICES = 96;
    private static final int LOGO_SLOTS = 18;
    /**
     * Across a fold, from the screen edge (0) to the fold's edge (1): at each stop, how far the grey sits between
     * the fold's dark base and its lit peak. Brightest just inside the crest.
     */
    private static final double[] FOLD_STOPS = {0.0, 0.67, 0.9, 0.975, 1.0};
    private static final double[] FOLD_LIGHT = {0.0, 0.08, 0.5, 1.0, 0.35};

    // Seconds of motion so far, shared by every screen that draws the backdrop so the waves never jump.
    private static double seconds;
    private static long lastFrameNanos;

    private MenuBackdrop() {
    }

    /** {@code mainMenu} tells the Menu Background module whether this is the main menu or another menu. */
    public static void render(Canvas canvas, int width, int height, boolean mainMenu) {
        advanceClock(System.nanoTime());
        canvas.rect(0f, 0f, width, height, BASE);
        MenuBackground wallpaper = Recte.modules().get(MenuBackground.class);
        boolean drewImage = wallpaper.draw(canvas, width, height, mainMenu);
        double band = bandWidth(width, height);
        if (band <= 0.0) {
            return;
        }
        if (!drewImage || wallpaper.keepsSideWaves()) {
            drawFolds(canvas, width, height, band, false);
            drawFolds(canvas, width, height, band, true);
        }
        drawLogos(canvas, width, height, band);
    }

    /** Frames more than half a second apart (a pause, a hitch) add nothing; others add at most a tenth of one. */
    private static void advanceClock(long now) {
        long elapsed = now - lastFrameNanos;
        if (lastFrameNanos != 0L && elapsed > 0L && elapsed <= 500_000_000L) {
            seconds += Math.min(0.1, elapsed / 1e9);
        }
        lastFrameNanos = now;
    }

    /** Width of each side band: up to a third of the screen, stopping short of the menu column. */
    static double bandWidth(int width, int height) {
        return Math.max(0.0, Math.min(width * 0.34, (width - MenuLayout.menuWidth(width)) / 2.0 - 18.0));
    }

    /** A fold's reach from the screen edge as a fraction of the band, at height {@code t} (0 top, 1 bottom). */
    static double foldReach(double t, double seconds, int layer, boolean right) {
        double phase = right ? 1.8 : 0.0;
        double wave = 0.7 + 0.15 * Math.sin(t * 4.5 + seconds * 0.075 + phase)
                + 0.08 * Math.sin(t * 8.2 - seconds * 0.045 + phase * 0.6 + layer * 0.19);
        return wave * (1.0 - layer * 0.133);
    }

    /** The grey of a fold at height {@code t} and {@code across} (0 at the screen edge, 1 at the fold's edge). */
    static int foldGrey(double t, int layer, boolean right, double across) {
        double lit = 0.5 + 0.5 * Math.cos(t * 3.8 + (right ? 1.5 : -0.6));
        double light = 0.0;
        for (int i = 1; i < FOLD_STOPS.length; i++) {
            if (across <= FOLD_STOPS[i]) {
                double within = (across - FOLD_STOPS[i - 1]) / (FOLD_STOPS[i] - FOLD_STOPS[i - 1]);
                light = FOLD_LIGHT[i - 1] + (FOLD_LIGHT[i] - FOLD_LIGHT[i - 1]) * Math.max(0.0, Math.min(1.0, within));
                break;
            }
        }
        double base = 8.0 + layer * 0.65 + lit * 2.0;
        double peak = 17.0 + layer * 2.4 + lit * (9.0 + layer * 0.6);
        return Colors.grey((int) Math.round(base + (peak - base) * light));
    }

    private static void drawFolds(Canvas canvas, int width, int height, double band, boolean right) {
        float sliceHeight = (float) height / SLICES;
        for (int layer = 0; layer < LAYERS; layer++) {
            // The next fold covers the inner two thirds of this one, so only the topmost draws its inner part.
            int firstStop = layer == LAYERS - 1 ? 0 : 1;
            for (int slice = 0; slice < SLICES; slice++) {
                double top = (double) slice / SLICES;
                double bottom = (slice + 1.0) / SLICES;
                double middle = (top + bottom) / 2.0;
                float edgeTop = (float) (band * foldReach(top, seconds, layer, right));
                float edgeBottom = (float) (band * foldReach(bottom, seconds, layer, right));
                float edge = (edgeTop + edgeBottom) / 2f;
                float sliceY = slice * sliceHeight;
                for (int stop = firstStop; stop < FOLD_STOPS.length - 1; stop++) {
                    float from = (float) (edge * FOLD_STOPS[stop]);
                    float to = (float) (edge * FOLD_STOPS[stop + 1]);
                    int inner = foldGrey(middle, layer, right, FOLD_STOPS[stop]);
                    int outer = foldGrey(middle, layer, right, FOLD_STOPS[stop + 1]);
                    if (right) {
                        canvas.horizontalGradient(width - to, sliceY, to - from, sliceHeight, outer, inner);
                    } else {
                        canvas.horizontalGradient(from, sliceY, to - from, sliceHeight, inner, outer);
                    }
                }
                // A soft edge as wide as the step to the neighbouring slices hides the stair the slices make.
                float feather = Math.max(1f, Math.abs(edgeBottom - edgeTop));
                int edgeColor = foldGrey(middle, layer, right, 1.0);
                int clear = edgeColor & 0x00FFFFFF;
                if (right) {
                    canvas.horizontalGradient(width - edge - feather, sliceY, feather, sliceHeight, clear, edgeColor);
                } else {
                    canvas.horizontalGradient(edge, sliceY, feather, sliceHeight, edgeColor, clear);
                }
            }
        }
    }

    private static void drawLogos(Canvas canvas, int width, int height, double band) {
        Texture logo = Recte.platform().textures().get("textures/logo.png");
        for (int slot = 0; slot < LOGO_SLOTS; slot++) {
            double depth = 0.25 + hash(slot, 3) * 0.75;
            double size = 8.0 + depth * 15.0;
            double half = size * 0.72;
            if (band < half * 2.0 + 6.0) {
                continue;
            }
            double phase = slot / 2 + hash(slot, 7) * 0.45;
            double progress = fraction(phase / 9.0 + seconds * (0.008 + depth * 0.009));
            double centerY = -half + progress * (height + half * 2.0);
            double fromEdge = Math.max(half + 2.0, Math.min(band - half - 2.0,
                    band * (0.12 + hash(slot, 11) * 0.68) + Math.sin(seconds * 0.13 + slot * 1.7) * band * 0.035));
            double centerX = slot % 2 == 1 ? width - fromEdge : fromEdge;
            double fade = Math.min(1.0, progress * 12.0) * Math.min(1.0, (1.0 - progress) * 12.0);
            double alpha = (0.09 + depth * 0.17) * fade;
            if (alpha < 0.001) {
                continue;
            }
            double turn = slot % 3 == 0 ? -1.0 : 1.0;
            double rotation = hash(slot, 19) * Math.PI * 2.0 + seconds * turn * (0.1 + hash(slot, 17) * 0.12);
            float side = Math.round(size);
            canvas.pushTransform();
            canvas.translate((float) centerX, (float) centerY);
            canvas.rotate((float) rotation);
            canvas.texture(logo, -side / 2f, -side / 2f, side, side, Colors.withAlpha(0xFFFFFFFF, alpha));
            canvas.popTransform();
        }
    }

    /** The reference's slot hash: a fixed pseudo-random value in [0, 1) per slot and salt. */
    static double hash(int slot, int salt) {
        long value = (slot + 1L) * 1103515245L + salt * 12345L;
        value = (value ^ value >>> 16) * 73244475L;
        return (value & 0xFFFFFFL) / 16777216.0;
    }

    private static double fraction(double value) {
        return value - Math.floor(value);
    }
}
