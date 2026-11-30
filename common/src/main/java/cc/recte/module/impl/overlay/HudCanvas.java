package cc.recte.module.impl.overlay;

import cc.recte.platform.FontRole;
import cc.recte.platform.Fonts;
import cc.recte.platform.Renderer;
import cc.recte.platform.Texture;

/**
 * Draws one HUD element in its own units, which the element's origin and scale map to GUI pixels, and paints the
 * shared panel look. Transforms are plain scales and positions are converted here, because the Renderer does not
 * transform clips.
 */
public final class HudCanvas {
    /** Fill of the watermark tiles, the card header and list rows. */
    static final int TILE = 0xF00C0C12;
    /** Inter Medium; sizes below are em sizes in element units. */
    private static final FontRole FONT = FontRole.MEDIUM;
    private static final int SWEEP = 0x0EFFFFFF;
    /** The sweep crosses the screen in 4 seconds, then rests for 2. */
    private static final double SWEEP_CYCLE_SECONDS = 6;
    private static final double SWEEP_TRAVEL_SECONDS = 4;
    private static final float SWEEP_HALF_WIDTH = 11;

    private final Renderer renderer;
    private final Fonts fonts;
    private final int screenWidth;
    private final long nanos;
    private final boolean glow;
    private final boolean sweep;
    private float originX;
    private float originY;
    private float scale = 1;

    public HudCanvas(Renderer renderer, Fonts fonts, int screenWidth, long nanos, boolean glow, boolean sweep) {
        this.renderer = renderer;
        this.fonts = fonts;
        this.screenWidth = screenWidth;
        this.nanos = nanos;
        this.glow = glow;
        this.sweep = sweep;
    }

    /** Puts the element's origin at a GUI point, at the given GUI pixels per element unit. */
    void place(float x, float y, float scale) {
        originX = x;
        originY = y;
        this.scale = scale;
    }

    /** GUI pixels per element unit. */
    float scale() {
        return scale;
    }

    double seconds() {
        return nanos / 1e9;
    }

    void rect(float x, float y, float width, float height, int argb) {
        renderer.rect(screenX(x), screenY(y), width * scale, height * scale, argb);
    }

    void roundedRect(float x, float y, float width, float height, float radius, int argb) {
        renderer.roundedRect(screenX(x), screenY(y), width * scale, height * scale, radius * scale, argb);
    }

    void verticalGradient(float x, float y, float width, float height, int topArgb, int bottomArgb) {
        renderer.verticalGradient(screenX(x), screenY(y), width * scale, height * scale, topArgb, bottomArgb);
    }

    void horizontalGradient(float x, float y, float width, float height, int leftArgb, int rightArgb) {
        renderer.horizontalGradient(screenX(x), screenY(y), width * scale, height * scale, leftArgb, rightArgb);
    }

    void texture(Texture texture, float x, float y, float width, float height, int tintArgb) {
        renderer.texture(texture, screenX(x), screenY(y), width * scale, height * scale, tintArgb);
    }

    void pushClip(float x, float y, float width, float height) {
        renderer.pushClip(screenX(x), screenY(y), width * scale, height * scale);
    }

    void popClip() {
        renderer.popClip();
    }

    /** Rounded up to whole element units, which the layouts add up. */
    int textWidth(String text, float size) {
        return (int) Math.ceil(fonts.width(FONT, text) * size / FONT.size());
    }

    float lineHeight(float size) {
        return fonts.lineHeight(FONT) * size / FONT.size();
    }

    /** Text at an em size in element units, its line box vertically centered in the given band. */
    void text(String text, float x, float bandTop, float bandHeight, float size, int argb) {
        float textScale = scale * size / FONT.size();
        float top = bandTop + (bandHeight - lineHeight(size)) / 2;
        renderer.pushTransform();
        renderer.scale(textScale, textScale);
        renderer.text(FONT, text, screenX(x) / textScale, screenY(top) / textScale, argb, false);
        renderer.popTransform();
    }

    /** A HUD panel: the fill, then the accent glow and the light sweep when they are on. */
    void panel(float x, float y, float width, float height, float radius, int fillArgb) {
        roundedRect(x, y, width, height, radius, fillArgb);
        glow(x, y, width, height, radius);
        sweep(x, y, width, height, radius);
    }

    /** An accent wash fading to the right and a faint accent rim, both stronger for a saturated accent. */
    void glow(float x, float y, float width, float height, float radius) {
        if (!glow) {
            return;
        }
        double strength = accentStrength();
        int wash = Colors.withAlpha(Accent.PRIMARY, 0.09 * strength);
        int washEnd = Colors.withAlpha(Colors.lerp(Accent.PRIMARY, Accent.SECONDARY, 0.5), 0);
        roundedHorizontalGradient(x, y, width, height, radius, wash, washEnd);
        int rim = Colors.withAlpha(Accent.PRIMARY, 0.12 * strength);
        renderer.roundedOutline(screenX(x), screenY(y), width * scale, height * scale, radius * scale, scale, rim);
    }

    /** The accent wash of one list row, strongest at the side its accent bar is on. */
    void rowGlow(float x, float y, float width, float height, boolean towardRight) {
        if (!glow) {
            return;
        }
        int wash = Colors.withAlpha(Accent.PRIMARY, 0.09 * accentStrength());
        int clear = wash & 0xFFFFFF;
        horizontalGradient(x, y, width, height, towardRight ? clear : wash, towardRight ? wash : clear);
    }

    /** A soft white band that crosses the whole screen, showing through every panel it passes. */
    void sweep(float x, float y, float width, float height, float radius) {
        if (!sweep) {
            return;
        }
        double travelled = seconds() % SWEEP_CYCLE_SECONDS / SWEEP_TRAVEL_SECONDS;
        if (travelled >= 1) {
            return;
        }
        float bandCenter = (float) (-2 * SWEEP_HALF_WIDTH + travelled * (screenWidth + 4 * SWEEP_HALF_WIDTH));
        float left = screenX(x + radius);
        float right = screenX(x + width - radius);
        if (bandCenter + SWEEP_HALF_WIDTH <= left || bandCenter - SWEEP_HALF_WIDTH >= right) {
            return;
        }
        float top = screenY(y);
        float bandHeight = height * scale;
        renderer.pushClip(left, top, right - left, bandHeight);
        renderer.horizontalGradient(bandCenter - SWEEP_HALF_WIDTH, top, SWEEP_HALF_WIDTH, bandHeight,
                SWEEP & 0xFFFFFF, SWEEP);
        renderer.horizontalGradient(bandCenter, top, SWEEP_HALF_WIDTH, bandHeight, SWEEP, SWEEP & 0xFFFFFF);
        renderer.popClip();
    }

    /**
     * A left-to-right gradient inside rounded corners. The Renderer has no rounded gradient, so this draws the full
     * width between the corners and inset bands above and below them; the corner squares stay unpainted.
     */
    private void roundedHorizontalGradient(float x, float y, float width, float height, float radius,
                                           int leftArgb, int rightArgb) {
        float r = Math.min(radius, Math.min(width, height) / 2);
        horizontalGradient(x, y + r, width, height - 2 * r, leftArgb, rightArgb);
        int insetLeft = Colors.lerp(leftArgb, rightArgb, r / width);
        int insetRight = Colors.lerp(leftArgb, rightArgb, 1 - r / width);
        horizontalGradient(x + r, y, width - 2 * r, r, insetLeft, insetRight);
        horizontalGradient(x + r, y + height - r, width - 2 * r, r, insetLeft, insetRight);
    }

    /** 0.4 for a grey accent up to 1 for a fully saturated one. */
    private static double accentStrength() {
        int red = Accent.PRIMARY >>> 16 & 0xFF;
        int green = Accent.PRIMARY >>> 8 & 0xFF;
        int blue = Accent.PRIMARY & 0xFF;
        int max = Math.max(red, Math.max(green, blue));
        int min = Math.min(red, Math.min(green, blue));
        double saturation = max == 0 ? 0 : (double) (max - min) / max;
        return 0.4 + 0.6 * saturation;
    }

    private float screenX(float x) {
        return originX + x * scale;
    }

    private float screenY(float y) {
        return originY + y * scale;
    }
}
