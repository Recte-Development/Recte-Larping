package cc.recte.gui.widget;

import cc.recte.gui.anim.Animation;
import cc.recte.gui.render.Canvas;
import cc.recte.gui.render.Shapes;
import cc.recte.platform.Fonts;
import cc.recte.platform.Input;
import cc.recte.platform.Keys;
import cc.recte.setting.NumberSetting;
import cc.recte.theme.Colors;
import cc.recte.theme.Theme;

import java.util.Locale;

/**
 * A number setting: drag or click the track, or click the value box and type a value (Enter or a click elsewhere
 * keeps it, Escape or an unreadable value restores the old one). Values snap to the setting's step.
 */
public final class Slider extends SettingWidget<NumberSetting> {
    private static final float BOX_WIDTH = 44f;

    private final TextField editor;
    private final Animation shown;
    private boolean dragging;
    /** The text the editor opened with; committed unchanged it keeps the value, which it may show rounded. */
    private String shownValue = "";

    public Slider(NumberSetting setting, Input input, Fonts fonts) {
        super(setting);
        shown = new Animation(fractionOf(setting));
        editor = new TextField(input, fonts, "", false, 32);
        editor.setOnEnter(this::commit);
    }

    private float trackX() {
        return controlX();
    }

    private float trackWidth() {
        return Math.max(1f, controlWidth() - BOX_WIDTH - 14f);
    }

    private float boxX() {
        return x + width - 4f - BOX_WIDTH;
    }

    @Override
    public void render(Canvas canvas, float mouseX, float mouseY) {
        double hover = renderRow(canvas, mouseX, mouseY, width / 2f - 12f, dragging || editor.isFocused());
        if (dragging) {
            setting.set(valueAt(setting, (mouseX - trackX()) / trackWidth()));
            shown.snap(fractionOf(setting));
        }
        double fraction = shown.animateTo(fractionOf(setting), Theme.SLIDER_MS);
        paintTrack(canvas, trackX(), y + height / 2f, trackWidth(), fraction, Math.max(hover, dragging ? 1.0 : 0.0),
                dragging);

        float boxY = y + 3f;
        if (editor.isFocused()) {
            editor.setBounds(boxX(), boxY, BOX_WIDTH, 20f);
            editor.render(canvas, mouseX, mouseY);
            return;
        }
        Shapes.field(canvas, boxX(), boxY, BOX_WIDTH, 20f, hover * 0.3);
        String value = canvas.ellipsize(FONT, format(setting.get(), setting.step()), BOX_WIDTH - 10f);
        canvas.text(FONT, value, boxX() + BOX_WIDTH - 6f - canvas.width(FONT, value), centeredTextY(canvas, boxY, 20f),
                Colors.lerp(Theme.TEXT_SECONDARY, Theme.TEXT, hover));
    }

    /** The reference's pill slider: a track that thickens with {@code emphasis} and a filled part ending in a knob. */
    private static void paintTrack(Canvas canvas, float trackX, float centerY, float trackWidth, double fraction,
                                   double emphasis, boolean dragging) {
        float height = 6f + (float) emphasis;
        float radius = height / 2f;
        float top = centerY - radius;
        canvas.roundedRect(trackX, top, trackWidth, height, radius, Colors.withAlpha(Theme.TEXT, 0.1));
        canvas.roundedOutline(trackX, top, trackWidth, height, radius, 1f, Colors.withAlpha(Theme.BORDER, 0.5));

        float fillWidth = Math.max(height, Math.min(trackWidth, trackWidth * (float) fraction + radius));
        if (emphasis > 0.01) {
            int glow = Colors.withAlpha(Theme.ACCENT, 0.35 * emphasis);
            Shapes.glow(canvas, trackX, top, fillWidth, height, radius, 5f, glow, glow);
        }
        Shapes.roundedGradient(canvas, trackX, top, fillWidth, height, radius,
                Colors.lerp(Theme.ACCENT, Theme.ACCENT_SECONDARY, 0.6), Theme.ACCENT);
        canvas.verticalGradient(trackX + radius, top, fillWidth - 2f * radius, height / 2f, 0x38FFFFFF, 0x00FFFFFF);

        float knob = height - 2.5f;
        float knobCenterX = trackX + fillWidth - radius;
        float knobX = knobCenterX - knob / 2f;
        float knobY = centerY - knob / 2f;
        Shapes.glow(canvas, knobX, knobY, knob, knob, knob / 2f, 1.5f, 0x46000000, 0x52000000);
        if (dragging) {
            int glow = Colors.withAlpha(Theme.ACCENT, 0.45);
            Shapes.glow(canvas, knobX, knobY, knob, knob, knob / 2f, 5f, glow, glow);
        }
        canvas.circle(knobCenterX, centerY, knob / 2f, 0xFFFFFFFF);
    }

    @Override
    public boolean mouseClicked(float mouseX, float mouseY, int button) {
        if (editor.isFocused()) {
            if (editor.mouseClicked(mouseX, mouseY, button)) {
                return true;
            }
            commit();
        }
        if (button != 0 || !contains(mouseX, mouseY)) {
            return false;
        }
        if (mouseX >= boxX()) {
            shownValue = format(setting.get(), setting.step());
            editor.setText(shownValue);
            editor.focus();
            editor.selectAll();
            return true;
        }
        if (mouseX >= trackX() - 4f && mouseX <= trackX() + trackWidth() + 4f) {
            dragging = true;
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(float mouseX, float mouseY, int button) {
        editor.mouseReleased(mouseX, mouseY, button);
        boolean wasDragging = dragging;
        dragging = false;
        return wasDragging;
    }

    @Override
    public boolean keyPressed(int key) {
        if (!editor.isFocused()) {
            return false;
        }
        if (key == Keys.ESCAPE) {
            editor.blur();
            return true;
        }
        return editor.keyPressed(key);
    }

    @Override
    public boolean charTyped(char character) {
        return editor.charTyped(character);
    }

    @Override
    public boolean capturesKeyboard() {
        return editor.isFocused();
    }

    @Override
    public void blur() {
        if (editor.isFocused()) {
            commit();
        }
        dragging = false;
    }

    private void commit() {
        Double typed = parse(editor.text());
        if (typed != null && !editor.text().equals(shownValue)) {
            setting.set(typed);
        }
        editor.blur();
    }

    static double fractionOf(NumberSetting setting) {
        return (setting.get() - setting.min()) / (setting.max() - setting.min());
    }

    /** The value at a point on the track, {@code fraction} 0 at its left end and 1 at its right, before snapping. */
    static double valueAt(NumberSetting setting, double fraction) {
        double clamped = Math.max(0.0, Math.min(1.0, fraction));
        return setting.min() + clamped * (setting.max() - setting.min());
    }

    /** The value with as many decimals as the step has, up to three. */
    static String format(double value, double step) {
        int decimals = 0;
        while (decimals < 3 && Math.abs(step * Math.pow(10, decimals) - Math.rint(step * Math.pow(10, decimals))) > 1e-9) {
            decimals++;
        }
        return String.format(Locale.ROOT, "%." + decimals + "f", value);
    }

    /** A typed number, with either a point or a comma as the decimal mark; null if it is not a finite number. */
    static Double parse(String text) {
        try {
            double value = Double.parseDouble(text.trim().replace(',', '.'));
            return Double.isNaN(value) || Double.isInfinite(value) ? null : value;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
