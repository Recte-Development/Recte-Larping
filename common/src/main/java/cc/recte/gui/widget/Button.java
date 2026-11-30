package cc.recte.gui.widget;

import cc.recte.gui.anim.Animation;
import cc.recte.gui.render.Canvas;
import cc.recte.gui.render.Shapes;
import cc.recte.platform.FontRole;
import cc.recte.theme.Colors;
import cc.recte.theme.Theme;

/** A labelled glass button that runs its action on a left click, with a hover glow and a press flash. */
public final class Button extends Widget {
    private static final FontRole FONT = FontRole.UI_MEDIUM;

    private final String label;
    private final String help;
    private final Runnable action;
    private final Animation hover = new Animation(0.0);
    private final Animation flash = new Animation(0.0);

    public Button(String label, String help, Runnable action) {
        this.label = label;
        this.help = help;
        this.action = action;
    }

    @Override
    public void render(Canvas canvas, float mouseX, float mouseY) {
        double hovered = hover.animateTo(contains(mouseX, mouseY) ? 1.0 : 0.0, Theme.HOVER_MS);
        double pressed = flash.animateTo(0.0, Theme.PRESS_MS);
        Shapes.field(canvas, x, y, width, height, 0.35 * hovered);
        if (pressed > 0.001) {
            canvas.roundedRect(x, y, width, height, Math.min(8f, height / 2f), Colors.withAlpha(Theme.TEXT, 0.07 * pressed));
        }
        String shown = canvas.ellipsize(FONT, label, width - 12f);
        canvas.text(FONT, shown, x + (width - canvas.width(FONT, shown)) / 2f,
                y + (height - canvas.lineHeight(FONT)) / 2f, Colors.lerp(Theme.TEXT_SECONDARY, Theme.TEXT, 0.6 + 0.4 * hovered));
    }

    @Override
    public boolean mouseClicked(float mouseX, float mouseY, int button) {
        if (button != 0 || !contains(mouseX, mouseY)) {
            return false;
        }
        flash.snap(1.0);
        action.run();
        return true;
    }

    @Override
    public String help() {
        return help;
    }
}
