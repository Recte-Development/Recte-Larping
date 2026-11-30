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
 * keeps it, Escape or an unreadable value restores the old one). Values snap to the setting's step. A setting
 * with a unit gets the reference's taller row: the value box beside the name and the track across the row below.
 */
public final class Slider extends SettingWidget<NumberSetting> {
    private static final float BOX_WIDTH = 44f;
    private static final float TALL_HEIGHT = 38f;

    private final TextField editor;
    private final Animation shown;
    private boolean dragging;
    /** The text the editor opened with; committed unchanged it keeps the value, which it may show rounded. */
    private String shownValue = "";
    /** Measured each frame, for clicks between frames. */
    private float boxWidth = BOX_WIDTH;

    public Slider(NumberSetting setting, Input input, Fonts fonts) {
        super(setting);
        shown = new Animation(fractionOf(setting));
        editor = new TextField(input, fonts, "", false, 32);
        editor.setOnEnter(this::commit);
    }

    private boolean isTall() {
        return !setting.suffix().isEmpty();
    }

    @Override
    public float rowHeight() {
        return isTall() ? TALL_HEIGHT : Theme.ROW_HEIGHT;
    }

    private float trackX() {
        return isTall() ? x + 6f : controlX();
    }

    private float trackWidth() {
        return Math.max(1f, isTall() ? width - 12f : controlWidth() - boxWidth - 14f);
    }

    private float trackCenterY() {
        return isTall() ? y + 31f : y + height / 2f;
    }

    private float boxX() {
        return x + width - 4f - boxWidth;
    }

    @Override
    public void render(Canvas canvas, float mouseX, float mouseY) {
        if (isTall()) {
            float widest = Math.max(canvas.width(FONT, display(setting, setting.min())),
                    canvas.width(FONT, display(setting, setting.max())));
            boxWidth = Math.max(BOX_WIDTH, Math.min(96f, widest + 10f));
        }
        float labelWidth = isTall() ? boxX() - x - 12f : width / 2f - 12f;
        double hover = renderRow(canvas, mouseX, mouseY, labelWidth, dragging || editor.isFocused());
        if (dragging) {
            double before = setting.get();
            setting.set(valueAt(setting, (mouseX - trackX()) / trackWidth()));
            if (setting.get() != before) {
                GuiSounds.play(GuiSounds.Sound.SLIDER);
            }
            shown.snap(fractionOf(setting));
        }
        double fraction = shown.animateTo(fractionOf(setting), Theme.SLIDER_MS);
        paintTrack(canvas, trackX(), trackCenterY(), trackWidth(), fraction, Math.max(hover, dragging ? 1.0 : 0.0),
                dragging);

        float boxY = y + 3f;
        if (editor.isFocused()) {
            editor.setBounds(boxX(), boxY, boxWidth, 20f);
            editor.render(canvas, mouseX, mouseY);
            return;
        }
        Shapes.field(canvas, boxX(), boxY, boxWidth, 20f, hover * 0.3);
        String value = canvas.ellipsize(FONT, display(setting, setting.get()), boxWidth - 10f);
        canvas.text(FONT, value, boxX() + boxWidth - 6f - canvas.width(FONT, value), centeredTextY(canvas, boxY, 20f),
                Colors.lerp(Theme.TEXT_SECONDARY, Theme.TEXT, hover));
    }

    /**
     * The reference's slider in the chosen style: a track, a filled part and a knob. Pill thickens with
     * {@code emphasis} and ends in a white knob; Minimal is a thin solid line with a ringed dark knob; Classic is a
     * fixed track with a ringed white knob.
     */
    private static void paintTrack(Canvas canvas, float trackX, float centerY, float trackWidth, double fraction,
                                   double emphasis, boolean dragging) {
        Theme.SliderStyle style = Theme.sliderStyle;
        int accent = Colors.readable(Theme.accentAt(trackX), Theme.CARD, Theme.TEXT);
        float height = style == Theme.SliderStyle.MINIMAL ? 2.5f + (float) emphasis
                : style == Theme.SliderStyle.CLASSIC ? 4f : 6f + (float) emphasis;
        float radius = height / 2f;
        float top = centerY - radius;
        double trackAlpha = style == Theme.SliderStyle.MINIMAL ? 0.16 : style == Theme.SliderStyle.CLASSIC ? 0.14 : 0.1;
        canvas.roundedRect(trackX, top, trackWidth, height, radius, Colors.withAlpha(Theme.TEXT, trackAlpha));
        if (style == Theme.SliderStyle.PILL) {
            canvas.roundedOutline(trackX, top, trackWidth, height, radius, 1f, Colors.withAlpha(Theme.BORDER, 0.5));
        }

        float fillWidth = Math.max(height, Math.min(trackWidth, trackWidth * (float) fraction + radius));
        if (style != Theme.SliderStyle.MINIMAL && emphasis > 0.01) {
            int glow = Colors.withAlpha(accent, (style == Theme.SliderStyle.CLASSIC ? 0.4 : 0.35) * emphasis);
            Shapes.glow(canvas, trackX, top, fillWidth, height, radius, 5f, glow, glow);
        }
        if (style == Theme.SliderStyle.MINIMAL) {
            canvas.roundedRect(trackX, top, fillWidth, height, radius, accent);
        } else {
            Shapes.roundedGradient(canvas, trackX, top, fillWidth, height, radius,
                    Colors.lerp(accent, Theme.ACCENT_SECONDARY, 0.6), accent);
        }
        if (style == Theme.SliderStyle.PILL) {
            canvas.verticalGradient(trackX + radius, top, fillWidth - 2f * radius, height / 2f, 0x38FFFFFF,
                    0x00FFFFFF);
        }

        float knobCenterX = trackX + fillWidth - radius;
        if (style != Theme.SliderStyle.PILL) {
            boolean minimal = style == Theme.SliderStyle.MINIMAL;
            float knobRadius = ((minimal ? 6f : 7f) + 2f * (float) emphasis) / 2f;
            canvas.circle(knobCenterX, centerY, knobRadius, accent);
            canvas.circle(knobCenterX, centerY, knobRadius - (minimal ? 1.25f : 1f), minimal ? Theme.CARD : 0xFFFFFFFF);
            return;
        }
        float knob = height - 2.5f;
        float knobX = knobCenterX - knob / 2f;
        float knobY = centerY - knob / 2f;
        Shapes.glow(canvas, knobX, knobY, knob, knob, knob / 2f, 1.5f, 0x46000000, 0x52000000);
        if (dragging) {
            int glow = Colors.withAlpha(accent, 0.45);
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
        boolean onFirstLine = !isTall() || mouseY < y + Theme.ROW_HEIGHT;
        if (onFirstLine && mouseX >= boxX()) {
            shownValue = editable(setting);
            editor.setText(shownValue);
            editor.focus();
            editor.selectAll();
            return true;
        }
        boolean onTrackLine = !isTall() || !onFirstLine;
        if (onTrackLine && mouseX >= trackX() - 4f && mouseX <= trackX() + trackWidth() + 4f) {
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
        Double typed = parse(setting, editor.text());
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

    /** A value as the row shows it: as a percentage of 1, or with the setting's unit. */
    static String display(NumberSetting setting, double value) {
        if (setting.isPercent()) {
            return format(value * 100.0, setting.step() * 100.0) + "%";
        }
        return format(value, setting.step()) + setting.suffix();
    }

    /** The current value as the value box opens for typing: the number alone, without the unit or percent sign. */
    static String editable(NumberSetting setting) {
        return setting.isPercent() ? format(setting.get() * 100.0, setting.step() * 100.0)
                : format(setting.get(), setting.step());
    }

    /** The value with as many decimals as the step has, up to three. */
    static String format(double value, double step) {
        int decimals = 0;
        while (decimals < 3 && Math.abs(step * Math.pow(10, decimals) - Math.rint(step * Math.pow(10, decimals))) > 1e-9) {
            decimals++;
        }
        return String.format(Locale.ROOT, "%." + decimals + "f", value);
    }

    /**
     * A typed value, with either a point or a comma as the decimal mark and the unit or percent sign allowed after
     * it; null if it is not a finite number.
     */
    static Double parse(NumberSetting setting, String text) {
        String number = text.trim();
        String unit = (setting.isPercent() ? "%" : setting.suffix()).trim();
        if (!unit.isEmpty() && number.endsWith(unit)) {
            number = number.substring(0, number.length() - unit.length()).trim();
        }
        try {
            double value = Double.parseDouble(number.replace(',', '.'));
            if (Double.isNaN(value) || Double.isInfinite(value)) {
                return null;
            }
            return setting.isPercent() ? value / 100.0 : value;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
