package cc.recte.module.impl.overlay;

import cc.recte.gui.render.Canvas;
import cc.recte.gui.render.Shapes;
import cc.recte.platform.EffectView;
import cc.recte.platform.FontRole;
import cc.recte.platform.Fonts;
import cc.recte.platform.ItemView;
import cc.recte.platform.Renderer;
import cc.recte.platform.Texture;
import cc.recte.theme.Theme;

import java.util.EnumMap;
import java.util.Map;

/**
 * Draws HUD elements in their own units, which each element's placement maps to GUI pixels, and paints the shared
 * panel look. Transforms are plain scales and positions are converted here, because the Renderer does not
 * transform clips.
 */
public final class HudCanvas {
    /** Fill of the watermark tiles, panel headers and list rows. */
    static final int TILE = 0xF00C0C12;
    /** Fill of titled panels below their header. */
    static final int BODY = 0xDC0A0A0C;
    static final int DIVIDER = 0x283C3C46;
    static final int LABEL = 0xFFECECEC;
    static final int VALUE = 0xFFB8B8C2;
    static final int WHITE = 0xFFFFFFFF;
    /** Blur behind panels, in GUI pixels; the platforms take it as three standard deviations. */
    private static final float BLUR_RADIUS = 12;
    /** The game font's capitals are 7 of its 9 pixel lines. */
    private static final float VANILLA_CAP_SHARE = 7 / 9f;
    /** Ems from the top of the reference's em box to its capitals' middle: baseline at 8/11, capitals 0.729 tall. */
    private static final float CAP_MIDDLE = 8 / 11f - 0.3645f;
    private static final String ELLIPSIS = "\u2026";
    private static final int SWEEP = 0x0EFFFFFF;
    /** The sweep crosses the screen in 4 seconds, then rests for 2. */
    private static final double SWEEP_CYCLE_SECONDS = 6;
    private static final double SWEEP_TRAVEL_SECONDS = 4;
    private static final float SWEEP_HALF_WIDTH = 11;

    private final Renderer renderer;
    private final Fonts fonts;
    private final HudLayout layout;
    private final int screenWidth;
    private final int screenHeight;
    private final long nanos;
    private final FontRole font;
    /** Element units per em of the font: its own size, or 9 for the game font's 9-pixel line. */
    private final float fontEm;
    private final boolean glow;
    private final boolean sweep;
    private final boolean blur;
    private final Map<HudElement, HudLayout.Bounds> placed = new EnumMap<HudElement, HudLayout.Bounds>(HudElement.class);
    private Canvas glowCanvas;
    private float originX;
    private float originY;
    private float scale = 1;

    /** Text is drawn in the font, Inter Medium or the game's font; sizes are em sizes in element units. */
    public HudCanvas(Renderer renderer, Fonts fonts, HudLayout layout, int screenWidth, int screenHeight, long nanos,
                     FontRole font, boolean glow, boolean sweep, boolean blur) {
        this.renderer = renderer;
        this.fonts = fonts;
        this.layout = layout;
        this.screenWidth = screenWidth;
        this.screenHeight = screenHeight;
        this.nanos = nanos;
        this.font = font;
        this.fontEm = font.isVanilla() ? 9 : font.size();
        this.glow = glow;
        this.sweep = sweep;
        this.blur = blur;
    }

    /** Places an element this many units wide and high by the layout; drawing is relative to its corner after. */
    public HudLayout.Bounds place(HudElement element, int width, int height) {
        HudLayout.Bounds bounds = layout.place(element, width, height, screenWidth, screenHeight);
        placed.put(element, bounds);
        originX = bounds.x;
        originY = bounds.y;
        scale = bounds.scale;
        return bounds;
    }

    /** The scale the layout gives an element before fitting it to the screen. */
    float chosenScale(HudElement element) {
        return (float) layout.scale(element);
    }

    /** Where each element drawn so far was placed. */
    public Map<HudElement, HudLayout.Bounds> placed() {
        return placed;
    }

    int screenWidth() {
        return screenWidth;
    }

    int screenHeight() {
        return screenHeight;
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

    void outline(float x, float y, float width, float height, float radius, float thickness, int argb) {
        renderer.roundedOutline(screenX(x), screenY(y), width * scale, height * scale, radius * scale,
                thickness * scale, argb);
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

    void item(ItemView item, float x, float y, float size) {
        renderer.item(item, screenX(x), screenY(y), size * scale);
    }

    void effectIcon(EffectView effect, float x, float y, float size) {
        renderer.effectIcon(effect, screenX(x), screenY(y), size * scale);
    }

    /** A player's face with the hat layer over it, cut from their skin; legacy skins are half as tall. */
    void face(Texture skin, float x, float y, float size) {
        float skinRows = skin.height() * 2 == skin.width() ? 32 : 64;
        float left = screenX(x);
        float top = screenY(y);
        float side = size * scale;
        renderer.texture(skin, left, top, side, side, 8 / 64f, 8 / skinRows, 16 / 64f, 16 / skinRows, WHITE);
        renderer.texture(skin, left, top, side, side, 40 / 64f, 8 / skinRows, 48 / 64f, 16 / skinRows, WHITE);
    }

    /** A stroke with round ends between two points, as icons and the speed curve are drawn. */
    void line(float x1, float y1, float x2, float y2, float thickness, int argb) {
        float length = (float) Math.hypot(x2 - x1, y2 - y1) * scale;
        float width = thickness * scale;
        renderer.pushTransform();
        renderer.translate(screenX(x1), screenY(y1));
        renderer.rotate((float) Math.atan2(y2 - y1, x2 - x1));
        renderer.roundedRect(-width / 2, -width / 2, length + width, width, width / 2, argb);
        renderer.popTransform();
    }

    /** Light spreading out of a rounded rectangle, from the inner color at its edge to clear. */
    void outerGlow(float x, float y, float width, float height, float radius, float spread, int innerArgb) {
        if (glowCanvas == null) {
            glowCanvas = new Canvas(renderer, fonts);
        }
        Shapes.glow(glowCanvas, screenX(x), screenY(y), width * scale, height * scale, radius * scale, spread * scale,
                innerArgb, innerArgb & 0xFFFFFF);
    }

    void pushClip(float x, float y, float width, float height) {
        renderer.pushClip(screenX(x), screenY(y), width * scale, height * scale);
    }

    void popClip() {
        renderer.popClip();
    }

    /** Rounded up to whole element units, which the layouts add up. */
    int textWidth(String text, float size) {
        return (int) Math.ceil(fonts.width(font, text) * size / fontEm);
    }

    float lineHeight(float size) {
        return fonts.lineHeight(font) * size / fontEm;
    }

    /** The text, or as much of it as fits before an ellipsis; empty when not even that fits. */
    String ellipsize(String text, float size, float maxWidth) {
        if (textWidth(text, size) <= maxWidth) {
            return text;
        }
        int end = text.length();
        while (end > 0) {
            end = text.offsetByCodePoints(end, -1);
            String shortened = text.substring(0, end) + ELLIPSIS;
            if (textWidth(shortened, size) <= maxWidth) {
                return shortened;
            }
        }
        return "";
    }

    /**
     * Text at an em size in element units, vertically centered in the given band: Inter by its line box, whose
     * middle is its capitals' middle, the game font by its capitals.
     */
    void text(String text, float x, float bandTop, float bandHeight, float size, int argb) {
        float textScale = scale * size / fontEm;
        float drawnHeight = font.isVanilla() ? VANILLA_CAP_SHARE * size : lineHeight(size);
        float top = bandTop + (bandHeight - drawnHeight) / 2;
        renderer.pushTransform();
        renderer.scale(textScale, textScale);
        renderer.text(font, text, screenX(x) / textScale, screenY(top) / textScale, argb, false);
        renderer.popTransform();
    }

    /** Text placed by the top of its em box, as the reference places small labels; its capitals' middle is below. */
    void textFromTop(String text, float x, float top, float size, int argb) {
        text(text, x, top + CAP_MIDDLE * size, 0, size, argb);
    }

    /** A HUD panel: frosted glass, the fill, then the accent glow and the light sweep, each when it is on. */
    void panel(float x, float y, float width, float height, float radius, int fillArgb) {
        blur(x, y, width, height, radius);
        roundedRect(x, y, width, height, radius, fillArgb);
        glow(x, y, width, height, radius);
        sweep(x, y, width, height, radius);
    }

    /**
     * A titled panel: the body, a header band over it, glow and sweep, then the divider, the title and an icon in
     * the accent color. A header height of 0 draws the body alone.
     */
    void frame(float x, float y, float width, float height, float radius, float headerHeight, String title,
               float titleSize, HudIcons.Icon icon) {
        blur(x, y, width, height, radius);
        roundedRect(x, y, width, height, radius, BODY);
        if (headerHeight > 0) {
            pushClip(x, y, width, headerHeight);
            roundedRect(x, y, width, height, radius, TILE);
            popClip();
        }
        glow(x, y, width, height, radius);
        sweep(x, y, width, height, radius);
        if (headerHeight <= 0) {
            return;
        }
        roundedRect(x + 2, y + headerHeight, width - 4, 1, 0.5f, DIVIDER);
        float inset = Math.max(6, radius);
        text(title, x + inset, y, headerHeight, titleSize, LABEL);
        float iconSize = titleSize + 1;
        icon.draw(this, x + width - inset - iconSize, y + (headerHeight - iconSize) / 2, iconSize, Theme.accent());
    }

    /** Frosted glass: what is drawn behind the rounded rectangle, blurred, when Blur Panels is on. */
    void blur(float x, float y, float width, float height, float radius) {
        if (blur) {
            renderer.blurBehind(screenX(x), screenY(y), width * scale, height * scale, radius * scale, BLUR_RADIUS);
        }
    }

    /** An accent wash fading to the right and a faint accent rim, both stronger for a saturated accent. */
    void glow(float x, float y, float width, float height, float radius) {
        if (!glow) {
            return;
        }
        double strength = accentStrength();
        int wash = Colors.withAlpha(Theme.accent(), 0.09 * strength);
        int washEnd = Colors.withAlpha(Colors.lerp(Theme.accent(), Theme.ACCENT_SECONDARY, 0.5), 0);
        roundedHorizontalGradient(x, y, width, height, radius, wash, washEnd);
        int rim = Colors.withAlpha(Theme.accent(), 0.12 * strength);
        renderer.roundedOutline(screenX(x), screenY(y), width * scale, height * scale, radius * scale, scale, rim);
    }

    /** The accent wash of one list row, strongest at the side its accent bar is on. */
    void rowGlow(float x, float y, float width, float height, boolean towardRight) {
        if (!glow) {
            return;
        }
        int wash = Colors.withAlpha(Theme.accent(), 0.09 * accentStrength());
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
    static double accentStrength() {
        int red = Theme.accent() >>> 16 & 0xFF;
        int green = Theme.accent() >>> 8 & 0xFF;
        int blue = Theme.accent() & 0xFF;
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
