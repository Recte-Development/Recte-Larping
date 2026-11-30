package cc.recte.gui.click;

import cc.recte.gui.anim.Animation;
import cc.recte.gui.anim.Easing;
import cc.recte.gui.render.Canvas;
import cc.recte.gui.render.Shapes;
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
    private static final float RADIUS = 10f;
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
        float lift = (float) hovered;
        canvas.pushTransform();
        canvas.translate(0f, -lift);
        if (lift > 0.01f) {
            Shapes.glow(canvas, x, y, width, height, RADIUS, 5f, Colors.multiplyAlpha(Theme.SHADOW, 0.25 * lift),
                    Colors.multiplyAlpha(Theme.SHADOW, 0.6 * lift));
        }
        if (on > 0.01) {
            int glow = Colors.withAlpha(Theme.ACCENT, 0.14 * on);
            Shapes.glow(canvas, x, y, width, height, RADIUS, 9f, glow, glow);
        }
        canvas.roundedRect(x, y, width, height, RADIUS, Colors.lerp(Theme.CARD, Theme.CARD_HOVER, hovered));
        if (on > 0.01) {
            Shapes.roundedGradient(canvas, x, y, width * 0.7f, height, RADIUS, Colors.withAlpha(Theme.ACCENT, 0.15 * on),
                    Colors.withAlpha(Theme.ACCENT, 0.0));
        }
        canvas.roundedOutline(x, y, width, height, RADIUS, 1f, Colors.lerp(
                Colors.withAlpha(Theme.BORDER, 0.55 + 0.25 * hovered), Colors.withAlpha(Theme.ACCENT, 0.55), 0.8 * on));
        renderRipple(canvas);
        if (chosen > 0.001) {
            canvas.roundedRect(x, y, width, height, RADIUS, Colors.withAlpha(Theme.TEXT, 0.045 * chosen));
            Shapes.rim(canvas, x, y, width, height, RADIUS, Colors.withAlpha(Theme.ACCENT, 0.28 * chosen),
                    Colors.withAlpha(Theme.ACCENT, 0.18 * chosen));
        }

        float textWidth = Math.max(1f, width - 84f);
        String name = canvas.ellipsize(FontRole.UI_MODULE, module.name(), textWidth);
        int nameColor = Colors.lerp(Colors.lerp(Theme.TEXT_SECONDARY, Theme.TEXT, 0.75 + 0.25 * hovered), Theme.TEXT, on);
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
            canvas.texture(starFilled, iconX, iconY, STAR_ICON, STAR_ICON, Colors.multiplyAlpha(Theme.ACCENT, filled));
        }
    }

    /** A circle spreading from the click point, clipped to the card, fading as it grows. */
    private void renderRipple(Canvas canvas) {
        long elapsed = System.nanoTime() - rippleStart;
        if (elapsed >= RIPPLE_NANOS) {
            return;
        }
        double t = elapsed / (double) RIPPLE_NANOS;
        float radius = 10f + (float) Easing.CUBIC_OUT.apply(t) * width * 0.9f;
        canvas.pushClip(x, y, width, height);
        canvas.circle(rippleX, rippleY, radius, Colors.withAlpha(Theme.ACCENT, 0.22 * (1.0 - t)));
        canvas.popClip();
    }

    @Override
    public boolean mouseClicked(float mouseX, float mouseY, int button) {
        if (!contains(mouseX, mouseY) || button > 1) {
            return false;
        }
        if (button == 0 && inStar(mouseX, mouseY)) {
            starPress.snap(1.0);
            favorites.toggle(module);
            onStar.run();
            return true;
        }
        rippleX = mouseX;
        rippleY = mouseY;
        rippleStart = System.nanoTime();
        if (button == 0 && inSwitch(mouseX, mouseY)) {
            module.toggle();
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
