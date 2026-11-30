package cc.recte.gui.widget;

import cc.recte.gui.anim.Animation;
import cc.recte.gui.render.Canvas;
import cc.recte.gui.render.Shapes;
import cc.recte.platform.FontRole;
import cc.recte.theme.Colors;
import cc.recte.theme.Theme;

/**
 * A labelled glass button that runs its action on a left click, with a hover glow and a press flash. Accent buttons
 * confirm and danger buttons destroy, as the reference marks Load, Save and Delete.
 */
public final class Button extends Widget {
    public enum Kind {
        PLAIN, ACCENT, DANGER
    }

    private final String label;
    private final String help;
    private final Kind kind;
    private final Runnable action;
    private final Animation hover = new Animation(0.0);
    private final Animation flash = new Animation(0.0);

    public Button(String label, String help, Runnable action) {
        this(label, help, Kind.PLAIN, action);
    }

    public Button(String label, String help, Kind kind, Runnable action) {
        this.label = label;
        this.help = help;
        this.kind = kind;
        this.action = action;
    }

    public String label() {
        return label;
    }

    @Override
    public void render(Canvas canvas, float mouseX, float mouseY) {
        double hovered = hover.animateTo(contains(mouseX, mouseY) ? 1.0 : 0.0, Theme.HOVER_MS);
        double pressed = flash.animateTo(0.0, Theme.PRESS_MS);
        float radius = Math.min(8f, height / 2f);
        Shapes.field(canvas, x, y, width, height, 0.35 * hovered);
        if (kind == Kind.ACCENT) {
            canvas.roundedRect(x, y, width, height, radius, Colors.withAlpha(Theme.accent(), 0.12 + 0.08 * hovered));
        }
        if (pressed > 0.001) {
            canvas.roundedRect(x, y, width, height, radius, Colors.withAlpha(Theme.TEXT, 0.07 * pressed));
        }
        FontRole font = height < 18f ? FontRole.UI_HELP : FontRole.UI_MEDIUM;
        String shown = canvas.ellipsize(font, label, width - 8f);
        int ink = kind == Kind.DANGER ? Theme.DANGER
                : Colors.lerp(Theme.TEXT_SECONDARY, Theme.TEXT, 0.6 + 0.4 * hovered);
        canvas.text(font, shown, x + (width - canvas.width(font, shown)) / 2f,
                y + (height - canvas.lineHeight(font)) / 2f, ink);
    }

    @Override
    public boolean mouseClicked(float mouseX, float mouseY, int button) {
        if (button != 0 || !contains(mouseX, mouseY)) {
            return false;
        }
        flash.snap(1.0);
        GuiSounds.play(GuiSounds.Sound.CLICK);
        action.run();
        return true;
    }

    @Override
    public String help() {
        return help;
    }
}
