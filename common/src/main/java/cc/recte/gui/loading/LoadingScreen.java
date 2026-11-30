package cc.recte.gui.loading;

import cc.recte.Recte;
import cc.recte.gui.anim.Easing;
import cc.recte.gui.render.Canvas;
import cc.recte.gui.render.Shapes;
import cc.recte.platform.FontRole;
import cc.recte.platform.Fonts;
import cc.recte.platform.Renderer;
import cc.recte.platform.Texture;
import cc.recte.theme.Colors;

/**
 * The reference's startup intro: on black, the logo fades in, growing and turning once as it settles, over a soft
 * glow while the name types itself out beneath it. When loading is done (progress 1) and the name is complete, the logo and name fade out,
 * then the black, and the intro draws nothing from then on. It may run before {@code Recte.init} and on Forge's
 * splash thread, so it uses only its arguments and its own clock.
 */
public final class LoadingScreen {
    private static final String TITLE = Recte.NAME;
    private static final FontRole TITLE_FONT = FontRole.LOADING_TITLE;
    /** Title box height {@link FontRole#LOADING_TITLE} is sized for: capitals half the box, as in the reference. */
    private static final float TITLE_FONT_BOX = 48f;
    private static final long FIRST_CHARACTER_MILLIS = 750;
    private static final long CHARACTER_MILLIS = 75;
    /** The name stays complete this long before the intro may fade. */
    private static final long HOLD_MILLIS = 425;
    private static final long BRAND_FADE_MILLIS = 400;
    private static final long BACKDROP_FADE_MILLIS = 500;

    private static final Clock CLOCK = new Clock();

    private LoadingScreen() {
    }

    public static void render(Renderer renderer, Fonts fonts, Texture logo, int width, int height, float progress) {
        Timing timing = CLOCK.frame(System.nanoTime(), progress >= 1f);
        double backdrop = 1.0 - timing.fade(BRAND_FADE_MILLIS, BACKDROP_FADE_MILLIS);
        if (backdrop <= 0.0) {
            return;
        }
        Canvas canvas = new Canvas(renderer, fonts);
        canvas.rect(0f, 0f, width, height, Colors.withAlpha(0xFF000000, backdrop));
        double brand = 1.0 - timing.fade(0, BRAND_FADE_MILLIS);
        if (brand <= 0.0) {
            return;
        }
        long elapsed = timing.elapsedMillis;
        double logoAlpha = Easing.SMOOTHSTEP.apply(elapsed / 450.0);
        double settle = Easing.CUBIC_OUT.apply(elapsed / 900.0);
        double logoScale = 0.82 + 0.18 * settle;

        int logoSize = Math.max(12, Math.min(104, Math.min(height / 5, width / 3)));
        int titleWidth = Math.max(1, Math.min(256, width - 32));
        int titleHeight = Math.max(1, titleWidth * 96 / 512);
        int gap = Math.max(8, logoSize / 6);
        int top = (height - logoSize - gap - titleHeight) / 2;
        float logoCenterX = width / 2f;
        float logoCenterY = top + logoSize / 2f;

        int glowSize = Math.min(Math.min(width, height), logoSize * 2);
        Shapes.radialGlow(canvas, logoCenterX, logoCenterY, glowSize / 2f,
                Colors.withAlpha(0xFFEAF2FF, 0.2 * brand * logoAlpha), 24,
                distance -> Math.exp(-Math.pow(distance / 0.3, 1.4)));
        float shownSize = (float) (logoSize * logoScale);
        canvas.pushTransform();
        canvas.translate(logoCenterX, logoCenterY);
        canvas.rotate((float) (-2.0 * Math.PI * (1.0 - settle)));
        canvas.texture(logo, -shownSize / 2f, -shownSize / 2f, shownSize, shownSize,
                Colors.withAlpha(0xFFFFFFFF, brand * logoAlpha));
        canvas.popTransform();

        int characters = charactersShown(elapsed);
        if (characters > 0) {
            float scale = titleHeight / TITLE_FONT_BOX;
            float titleTop = top + logoSize + gap;
            canvas.pushTransform();
            canvas.translate((width - canvas.width(TITLE_FONT, TITLE) * scale) / 2f,
                    titleTop + (titleHeight - canvas.lineHeight(TITLE_FONT) * scale) / 2f);
            canvas.scale(scale, scale);
            canvas.text(TITLE_FONT, TITLE.substring(0, TITLE.offsetByCodePoints(0, characters)), 0f, 0f,
                    Colors.withAlpha(0xFFF4F4F6, brand));
            canvas.popTransform();
        }
    }

    /** How many characters of the name the typewriter shows {@code elapsedMillis} into the intro. */
    static int charactersShown(long elapsedMillis) {
        long typed = Math.floorDiv(elapsedMillis - FIRST_CHARACTER_MILLIS, CHARACTER_MILLIS);
        return (int) Math.max(0L, Math.min(TITLE.codePointCount(0, TITLE.length()), typed));
    }

    /** The earliest time, from the first frame, at which the intro may start fading. */
    static long minimumMillis() {
        return FIRST_CHARACTER_MILLIS + TITLE.codePointCount(0, TITLE.length()) * CHARACTER_MILLIS + HOLD_MILLIS;
    }

    /** One frame's place in the intro. */
    static final class Timing {
        final long elapsedMillis;
        /** Milliseconds since the fade began, or -1 while it has not. */
        final long fadingMillis;

        Timing(long elapsedMillis, long fadingMillis) {
            this.elapsedMillis = elapsedMillis;
            this.fadingMillis = fadingMillis;
        }

        /** 0 to 1 over {@code duration} milliseconds, starting {@code delay} after the fade began. */
        double fade(long delay, long duration) {
            if (fadingMillis < 0) {
                return 0.0;
            }
            return Easing.SMOOTHSTEP.apply((fadingMillis - delay) / (double) duration);
        }
    }

    /**
     * Intro time that stands still while frames stall: a gap over 50 ms between frames counts as 50 ms, so a
     * hitch pauses the animation instead of skipping it.
     */
    static final class Clock {
        private static final long MAX_STEP_NANOS = 50_000_000L;
        // nanoTime may be negative, so "not yet" needs flags rather than sentinel values.
        private boolean started;
        private boolean ready;
        private long lastNanos;
        private long stalledNanos;
        private long startedNanos;
        private long readyMillis;

        synchronized Timing frame(long nowNanos, boolean loaded) {
            if (started) {
                nowNanos = Math.max(nowNanos, lastNanos);
                long step = nowNanos - lastNanos;
                if (step > MAX_STEP_NANOS) {
                    stalledNanos += step - MAX_STEP_NANOS;
                }
            } else {
                started = true;
                startedNanos = nowNanos;
            }
            lastNanos = nowNanos;
            long elapsedMillis = (nowNanos - stalledNanos - startedNanos) / 1_000_000L;
            if (loaded && !ready) {
                ready = true;
                readyMillis = elapsedMillis;
            }
            if (!ready) {
                return new Timing(elapsedMillis, -1L);
            }
            long fadeStart = Math.max(readyMillis, minimumMillis());
            return new Timing(elapsedMillis, Math.max(-1L, elapsedMillis - fadeStart));
        }
    }
}
