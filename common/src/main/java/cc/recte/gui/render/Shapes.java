package cc.recte.gui.render;

import cc.recte.theme.Colors;
import cc.recte.theme.Theme;

import java.util.function.DoubleUnaryOperator;

/**
 * The reference GUI's composite shapes, built from the platform's flat primitives. The reference draws glows,
 * shadows and two-tone rims with a signed-distance shader; here they are layered rounded rectangles.
 */
public final class Shapes {
    private static final DoubleUnaryOperator GLOW_FALLOFF = t -> Math.exp(-4.8 * t * t);

    private Shapes() {
    }

    /**
     * Light or shadow spreading outward from a rounded rectangle. Its color runs from {@code innerArgb} at the
     * edge to {@code outerArgb} at {@code spread}, fading like the reference's {@code exp(-4.8 t^2)} falloff.
     */
    public static void glow(Canvas canvas, float x, float y, float width, float height, float radius, float spread,
                            int innerArgb, int outerArgb) {
        if (spread <= 0f || Colors.alpha(innerArgb) == 0 && Colors.alpha(outerArgb) == 0) {
            return;
        }
        int steps = Math.max(2, Math.min(8, Math.round(spread / 3f)));
        double[] coverage = new double[steps];
        int[] colors = new int[steps];
        for (int i = 0; i < steps; i++) {
            double t = (i + 0.5) / steps;
            colors[i] = Colors.lerp(innerArgb, outerArgb, t);
            coverage[i] = Colors.alpha(colors[i]) / 255.0 * GLOW_FALLOFF.applyAsDouble(t);
        }
        double[] layers = layerAlphas(coverage);
        for (int i = steps - 1; i >= 0; i--) {
            float grow = spread * (i + 1) / steps;
            canvas.roundedRect(x - grow, y - grow, width + 2 * grow, height + 2 * grow, radius + grow,
                    Colors.withAlpha(colors[i], layers[i]));
        }
    }

    /**
     * Alphas for nested same-color layers, outermost last, so that the region covered by layers {@code i} and
     * up ends up with {@code coverage[i]}. Coverage must not grow outward.
     */
    static double[] layerAlphas(double[] coverage) {
        int count = coverage.length;
        double[] alphas = new double[count];
        alphas[count - 1] = coverage[count - 1];
        for (int i = count - 2; i >= 0; i--) {
            double outer = Math.min(coverage[i + 1], 0.999);
            alphas[i] = Math.max(0.0, 1.0 - (1.0 - coverage[i]) / (1.0 - outer));
        }
        return alphas;
    }

    /** A soft disc whose alpha falls from the center to the rim as {@code falloff} of the distance in [0, 1]. */
    public static void radialGlow(Canvas canvas, float centerX, float centerY, float radius, int argb, int steps,
                                  DoubleUnaryOperator falloff) {
        double[] coverage = new double[steps];
        for (int i = 0; i < steps; i++) {
            coverage[i] = Colors.alpha(argb) / 255.0 * falloff.applyAsDouble((i + 0.5) / steps);
        }
        double[] layers = layerAlphas(coverage);
        for (int i = steps - 1; i >= 0; i--) {
            canvas.circle(centerX, centerY, radius * (i + 1) / steps, Colors.withAlpha(argb, layers[i]));
        }
    }

    /**
     * A one-unit outline whose color runs from top to bottom: the fainter color all around, then the stronger one
     * laid over four shrinking bands from its own edge, clipped, so the steps meet without seams.
     */
    public static void rim(Canvas canvas, float x, float y, float width, float height, float radius,
                           int topArgb, int bottomArgb) {
        boolean topStronger = Colors.alpha(topArgb) >= Colors.alpha(bottomArgb);
        int faint = topStronger ? bottomArgb : topArgb;
        int strong = topStronger ? topArgb : bottomArgb;
        canvas.roundedOutline(x, y, width, height, radius, 1f, faint);
        if (faint == strong) {
            return;
        }
        double base = Colors.alpha(faint) / 255.0;
        double full = Colors.alpha(strong) / 255.0;
        double previous = base;
        for (int step = 1; step <= 4; step++) {
            double level = base + (full - base) * step / 4.0;
            overlayBand(canvas, x, y, width, height, radius, strong, topStronger, 1f - step / 5f, over(previous, level));
            previous = level;
        }
    }

    private static void overlayBand(Canvas canvas, float x, float y, float width, float height, float radius,
                                    int argb, boolean fromTop, float fraction, double alpha) {
        if (alpha <= 0.0) {
            return;
        }
        float bandHeight = height * fraction;
        canvas.pushClip(x - 1f, fromTop ? y - 1f : y + height - bandHeight, width + 2f, bandHeight + 1f);
        canvas.roundedOutline(x, y, width, height, radius, 1f, Colors.withAlpha(argb, alpha));
        canvas.popClip();
    }

    /** The alpha that, drawn over {@code below}, gives {@code wanted} in total. */
    private static double over(double below, double wanted) {
        return below >= 1.0 ? 0.0 : (wanted - below) / (1.0 - below);
    }

    /**
     * A rounded rectangle filled left to right from one color to the other: a gradient between the rounded ends,
     * and each end, clipped from a rounded rectangle, in its end color.
     */
    public static void roundedGradient(Canvas canvas, float x, float y, float width, float height, float radius,
                                       int leftArgb, int rightArgb) {
        float end = Math.min(radius, Math.min(width, height) / 2f);
        if (Colors.alpha(leftArgb) > 0) {
            canvas.pushClip(x, y, end, height);
            canvas.roundedRect(x, y, 2f * end, height, end, leftArgb);
            canvas.popClip();
        }
        canvas.horizontalGradient(x + end, y, width - 2f * end, height, Colors.lerp(leftArgb, rightArgb,
                end / width), Colors.lerp(leftArgb, rightArgb, 1.0 - end / width));
        if (Colors.alpha(rightArgb) > 0) {
            canvas.pushClip(x + width - end, y, end, height);
            canvas.roundedRect(x + width - 2f * end, y, 2f * end, height, end, rightArgb);
            canvas.popClip();
        }
    }

    /** The glass control well behind text fields and value boxes; {@code focus} 0..1 lights its rim and glow. */
    public static void field(Canvas canvas, float x, float y, float width, float height, double focus) {
        float radius = Math.min(8f, height / 2f) * Theme.rounding;
        int rimAccent = Colors.withAlpha(Theme.accent(), 0.9);
        if (focus > 0.001) {
            int glow = Colors.withAlpha(Theme.accent(), 0.24 * focus);
            glow(canvas, x, y, width, height, radius, 7f, glow, glow);
        }
        canvas.roundedRect(x, y, width, height, radius, Colors.withAlpha(Theme.TEXT, 0.055 + 0.03 * focus));
        rim(canvas, x, y, width, height, radius, Colors.lerp(Theme.RIM_TOP, rimAccent, focus),
                Colors.lerp(Theme.RIM_BOTTOM, rimAccent, focus));
    }

    /** The raised surface of dropdowns and pickers, with its shadow. */
    public static void popup(Canvas canvas, float x, float y, float width, float height) {
        glow(canvas, x, y, width, height, Theme.RADIUS_POPUP, 16f, Colors.multiplyAlpha(Theme.SHADOW, 0.35),
                Colors.multiplyAlpha(Theme.SHADOW, 0.7));
        canvas.roundedRect(x, y, width, height, Theme.RADIUS_POPUP, Theme.RAISED);
        canvas.roundedOutline(x, y, width, height, Theme.RADIUS_POPUP, 1f, Theme.RIM_TOP);
    }

    /**
     * The window and sidebar glass: a soft drop shadow, the translucent fill and a rim that is brighter on top.
     */
    public static void panel(Canvas canvas, float x, float y, float width, float height) {
        glow(canvas, x, y, width, height, Theme.RADIUS_WINDOW, 30f, Colors.multiplyAlpha(Theme.SHADOW, 0.25),
                Theme.SHADOW);
        glow(canvas, x, y, width, height, Theme.RADIUS_WINDOW, 6f, Colors.multiplyAlpha(Theme.SHADOW, 0.45),
                Colors.multiplyAlpha(Theme.SHADOW, 0.7));
        canvas.roundedRect(x, y, width, height, Theme.RADIUS_WINDOW, Theme.WINDOW);
        rim(canvas, x, y, width, height, Theme.RADIUS_WINDOW, Theme.PANEL_RIM_TOP, Theme.RIM_BOTTOM);
    }

    /** A two-unit scrollbar thumb for {@code scroll} out of {@code content - view}; nothing when it all fits. */
    public static void scrollbar(Canvas canvas, float x, float y, float view, float content, float scroll) {
        if (content <= view) {
            return;
        }
        float thumb = Math.min(view, Math.max(18f, view * view / content));
        float offset = (view - thumb) * scroll / (content - view);
        canvas.roundedRect(x, y + offset, 2f, thumb, 1f, Colors.withAlpha(Theme.TEXT_SECONDARY, 0.4));
    }
}
