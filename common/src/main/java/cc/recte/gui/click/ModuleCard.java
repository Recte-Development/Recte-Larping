package cc.recte.gui.click;

import cc.recte.gui.anim.Animation;
import cc.recte.gui.anim.Easing;
import cc.recte.gui.render.Canvas;
import cc.recte.gui.render.Shapes;
import cc.recte.gui.widget.GuiSounds;
import cc.recte.gui.widget.Toggle;
import cc.recte.gui.widget.Widget;
import cc.recte.module.Module;
import cc.recte.platform.FontRole;
import cc.recte.platform.Texture;
import cc.recte.theme.Colors;
import cc.recte.theme.Theme;

/**
 * A module in the list: its name, an optional second line, its favorite star and its switch. The switch toggles
 * the module and the star stars it; a click anywhere else selects it for the inspector. Cards lift under the
 * pointer, glow while the module is on and ripple from a click, as in the reference's default card style.
 */
final class ModuleCard extends Widget {
    private static final long RIPPLE_NANOS = 650_000_000L;
    private static final float STAR_BOX = 22f;
    private static final float STAR_ICON = 11f;

    final Module module;
    private final Favorites favorites;
    private final Texture star;
    private final Texture starFilled;
    private final Runnable onSelect;
    private final Runnable onStar;
    private final Animation hover = new Animation(0.0);
    private final Animation enabled;
    private final Animation selection = new Animation(0.0);
    private final Animation starHover = new Animation(0.0);
    private final Animation starFill;
    private final Animation starPress = new Animation(0.0);
    /** Whether the pointer was on the star last frame, for the help line. */
    private boolean starHovered;
    /** Shown under the name while searching: the module's tab. */
    String subtitle = "";
    boolean selected;
    private float rippleX;
    private float rippleY;
    private long rippleStart = System.nanoTime() - RIPPLE_NANOS;

    ModuleCard(Module module, Favorites favorites, Texture star, Texture starFilled, Runnable onSelect,
               Runnable onStar) {
        this.module = module;
        this.favorites = favorites;
        this.star = star;
        this.starFilled = starFilled;
        this.onSelect = onSelect;
        this.onStar = onStar;
        enabled = new Animation(module.isEnabled() ? 1.0 : 0.0);
        starFill = new Animation(favorites.contains(module) ? 1.0 : 0.0);
    }

    private float starX() {
        return x + width - 62f;
    }

    private float starY() {
        return y + (height - STAR_BOX) / 2f;
    }

    private boolean inStar(float pointX, float pointY) {
        return pointX >= starX() && pointX < starX() + STAR_BOX && pointY >= starY() && pointY < starY() + STAR_BOX;
    }

    private float switchX() {
        return x + width - 32f;
    }

    private float switchY() {
        return y + (height - Toggle.SWITCH_HEIGHT) / 2f;
    }

    private boolean inSwitch(float pointX, float pointY) {
        return pointX >= switchX() - 4f && pointX < switchX() + Toggle.SWITCH_WIDTH + 4f && pointY >= y && pointY < y + height;
    }

    @Override
    public void render(Canvas canvas, float mouseX, float mouseY) {
        double hovered = hover.animateTo(contains(mouseX, mouseY) ? 1.0 : 0.0, Theme.HOVER_MS);
        double on = enabled.animateTo(module.isEnabled() ? 1.0 : 0.0, Theme.SWITCH_MS);
        double chosen = selection.animateTo(selected ? 1.0 : 0.0, Theme.SWITCH_MS);
        float radius = Theme.RADIUS_CARD;
        int background = Colors.lerp(Theme.CARD, Theme.CARD_HOVER, hovered) | 0xFF000000;
        int accent = Colors.readable(Theme.accentAt(x), background, Theme.TEXT);
        boolean flat = Theme.cardStyle == Theme.CardStyle.FLAT;
        boolean washes = Theme.enabledStyle == Theme.EnabledStyle.GLOW || Theme.enabledStyle == Theme.EnabledStyle.TINT;
        float lift = Theme.hoverLift ? (float) hovered : 0f;
        canvas.pushTransform();
        canvas.translate(0f, -lift);
        if (lift > 0.01f && !flat) {
            Shapes.glow(canvas, x, y, width, height, radius, 5f, Colors.multiplyAlpha(Theme.SHADOW, 0.25 * lift),
                    Colors.multiplyAlpha(Theme.SHADOW, 0.6 * lift));
        }
        if (on > 0.01 && Theme.enabledStyle == Theme.EnabledStyle.GLOW) {
            int glow = Colors.withAlpha(accent, 0.14 * on);
            Shapes.glow(canvas, x, y, width, height, radius, 9f, glow, glow);
        }
        if (Theme.cardStyle == Theme.CardStyle.FILLED) {
            canvas.roundedRect(x, y, width, height, radius, background);
        } else if (flat) {
            canvas.roundedRect(x, y, width, height, radius, Colors.multiplyAlpha(background, 0.75));
        } else if (hovered > 0.001) {
            canvas.roundedRect(x, y, width, height, radius, Colors.withAlpha(Theme.TEXT, 0.035 * hovered));
        }
        if (on > 0.01 && washes) {
            double wash = Theme.enabledStyle == Theme.EnabledStyle.GLOW ? 0.15 : 0.22;
            Shapes.roundedGradient(canvas, x, y, width * 0.7f, height, radius, Colors.withAlpha(accent, wash * on),
                    Colors.withAlpha(accent, 0.0));
        }
        if (!flat) {
            double contour = (Theme.cardStyle == Theme.CardStyle.OUTLINE ? 0.85 : 0.55) + 0.25 * hovered;
            canvas.roundedOutline(x, y, width, height, radius, 1f, Colors.lerp(Colors.withAlpha(Theme.BORDER, contour),
                    Colors.withAlpha(accent, 0.55), washes ? 0.8 * on : 0.0));
        }
        renderRipple(canvas, accent);
        if (chosen > 0.001) {
            canvas.roundedRect(x, y, width, height, radius, Colors.withAlpha(Theme.TEXT, 0.045 * chosen));
            Shapes.rim(canvas, x, y, width, height, radius, Colors.withAlpha(accent, 0.28 * chosen),
                    Colors.withAlpha(accent, 0.18 * chosen));
            paintContourLight(canvas, radius, accent, chosen);
        }

        float textWidth = Math.max(1f, width - 84f);
        String name = canvas.ellipsize(FontRole.UI_MODULE, module.name(), textWidth);
        int nameBase = Colors.lerp(Theme.TEXT_SECONDARY, Theme.TEXT, 0.75 + 0.25 * hovered);
        int nameColor = Colors.lerp(nameBase, Theme.enabledStyle == Theme.EnabledStyle.TEXT ? accent : Theme.TEXT, on);
        float nameHeight = canvas.lineHeight(FontRole.UI_MODULE);
        if (subtitle.isEmpty()) {
            canvas.text(FontRole.UI_MODULE, name, x + 12f, y + (height - nameHeight) / 2f, nameColor);
        } else {
            float subtitleHeight = canvas.lineHeight(FontRole.UI_BODY);
            float blockTop = y + (height - nameHeight - subtitleHeight) / 2f;
            canvas.text(FontRole.UI_MODULE, name, x + 12f, blockTop, nameColor);
            canvas.text(FontRole.UI_BODY, canvas.ellipsize(FontRole.UI_BODY, subtitle, textWidth), x + 12f,
                    blockTop + nameHeight, Theme.TEXT_SECONDARY);
        }
        renderStar(canvas, mouseX, mouseY + lift);
        Toggle.paintSwitch(canvas, switchX(), switchY(), on);
        canvas.popTransform();
    }

    /** The reference's star: an outline that brightens under the pointer, filled with the accent while starred. */
    private void renderStar(Canvas canvas, float mouseX, float mouseY) {
        starHovered = inStar(mouseX, mouseY);
        double hovered = starHover.animateTo(starHovered ? 1.0 : 0.0, Theme.HOVER_MS);
        double pressed = starPress.animateTo(0.0, Theme.PRESS_MS);
        double filled = starFill.animateTo(favorites.contains(module) ? 1.0 : 0.0, Theme.HOVER_MS);
        if (hovered > 0.001 || pressed > 0.001) {
            canvas.roundedRect(starX(), starY(), STAR_BOX, STAR_BOX, Theme.RADIUS_CONTROL,
                    Colors.withAlpha(Theme.TEXT, 0.07 * hovered + 0.07 * pressed));
        }
        float iconX = starX() + (STAR_BOX - STAR_ICON) / 2f;
        float iconY = starY() + (STAR_BOX - STAR_ICON) / 2f;
        canvas.texture(star, iconX, iconY, STAR_ICON, STAR_ICON,
                Colors.lerp(Theme.TEXT_SECONDARY, Theme.TEXT, 0.5 * hovered));
        if (filled > 0.001) {
            canvas.texture(starFilled, iconX, iconY, STAR_ICON, STAR_ICON, Colors.multiplyAlpha(Theme.accent(), filled));
        }
    }

    /** A circle spreading from the click point, clipped to the card, fading as it grows. */
    private void renderRipple(Canvas canvas, int accent) {
        long elapsed = System.nanoTime() - rippleStart;
        if (elapsed >= RIPPLE_NANOS) {
            return;
        }
        double t = elapsed / (double) RIPPLE_NANOS;
        float radius = 10f + (float) Easing.CUBIC_OUT.apply(t) * width * 0.9f;
        canvas.pushClip(x, y, width, height);
        canvas.circle(rippleX, rippleY, radius, Colors.withAlpha(accent, 0.22 * (1.0 - t)));
        canvas.popClip();
    }

    /**
     * The reference's contour light round the selected card: a head running clockwise once every 6 seconds from the
     * left end of the top edge, with a tail fading over a third of the outline and a glint just ahead of it.
     */
    private void paintContourLight(Canvas canvas, float radius, int accent, double strength) {
        double head = System.nanoTime() / 1e9 / 6.0 % 1.0;
        float corner = Math.min(radius, Math.min(width, height) / 2f);
        float across = width - 2f * corner;
        float down = height - 2f * corner;
        float arc = (float) (Math.PI / 2.0) * corner;
        float perimeter = 2f * (across + down) + 4f * arc;
        int samples = Math.max(16, (int) perimeter);
        float[] point = new float[2];
        for (int i = 0; i < samples; i++) {
            double behind = ((head - (double) i / samples) % 1.0 + 1.0) % 1.0;
            double tail = Math.max(1.0 - behind / 0.32, 0.0);
            double light = Math.max(tail * tail, Math.exp(-Math.pow((1.0 - behind) / 0.012, 2.0)));
            if (light < 0.01) {
                continue;
            }
            outlinePoint(perimeter * i / samples, corner, across, down, arc, point);
            int color = Colors.lerp(accent, 0xFFFFFFFF, 0.35 * Math.pow(light, 6.0));
            canvas.circle(point[0], point[1], 0.55f, Colors.withAlpha(color, strength * light));
        }
    }

    /** The point {@code distance} along the rounded outline, clockwise from the left end of the top edge. */
    private void outlinePoint(float distance, float corner, float across, float down, float arc, float[] point) {
        float[] lengths = {across, arc, down, arc, across, arc, down, arc};
        int segment = 0;
        while (segment < 7 && distance > lengths[segment]) {
            distance -= lengths[segment];
            segment++;
        }
        double turn = arc > 0f ? distance / arc * Math.PI / 2.0 : 0.0;
        float sin = corner * (float) Math.sin(turn);
        float cos = corner * (float) Math.cos(turn);
        float right = x + width - corner;
        float bottom = y + height - corner;
        switch (segment) {
            case 0:
                set(point, x + corner + distance, y);
                break;
            case 1:
                set(point, right + sin, y + corner - cos);
                break;
            case 2:
                set(point, x + width, y + corner + distance);
                break;
            case 3:
                set(point, right + cos, bottom + sin);
                break;
            case 4:
                set(point, right - distance, y + height);
                break;
            case 5:
                set(point, x + corner - sin, bottom + cos);
                break;
            case 6:
                set(point, x, bottom - distance);
                break;
            default:
                set(point, x + corner - cos, y + corner - sin);
                break;
        }
    }

    private static void set(float[] point, float pointX, float pointY) {
        point[0] = pointX;
        point[1] = pointY;
    }

    @Override
    public boolean mouseClicked(float mouseX, float mouseY, int button) {
        if (!contains(mouseX, mouseY) || button > 1) {
            return false;
        }
        if (button == 0 && inStar(mouseX, mouseY)) {
            starPress.snap(1.0);
            favorites.toggle(module);
            GuiSounds.play(GuiSounds.Sound.CLICK);
            onStar.run();
            return true;
        }
        if (Theme.ripple && button == 0) {
            rippleX = mouseX;
            rippleY = mouseY;
            rippleStart = System.nanoTime();
        }
        if (button == 0 && inSwitch(mouseX, mouseY)) {
            module.toggle();
            GuiSounds.play(module.isEnabled() ? GuiSounds.Sound.ON : GuiSounds.Sound.OFF);
        } else {
            onSelect.run();
        }
        return true;
    }

    @Override
    public String help() {
        if (starHovered) {
            return favorites.contains(module) ? "Remove from favorites" : "Add to favorites";
        }
        return module.description();
    }
}
