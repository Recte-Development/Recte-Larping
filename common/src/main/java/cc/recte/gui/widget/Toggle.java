package cc.recte.gui.widget;

import cc.recte.gui.anim.Animation;
import cc.recte.gui.render.Canvas;
import cc.recte.gui.render.Shapes;
import cc.recte.setting.BooleanSetting;
import cc.recte.theme.Colors;
import cc.recte.theme.Theme;

/** A boolean setting: the whole row flips it, the switch on the right shows it. */
public final class Toggle extends SettingWidget<BooleanSetting> {
    public static final float SWITCH_WIDTH = 24f;
    public static final float SWITCH_HEIGHT = 13f;
    private static final int OFF_TRACK = Colors.lerp(Theme.SURFACE_DEEPEST, Theme.TEXT, 0.12);
    private static final int OFF_KNOB = 0xFFC9C9D0;

    private final Animation state;

    public Toggle(BooleanSetting setting) {
        super(setting);
        state = new Animation(setting.isOn() ? 1.0 : 0.0);
    }

    @Override
    public void render(Canvas canvas, float mouseX, float mouseY) {
        renderRow(canvas, mouseX, mouseY, width - 42f, false);
        paintSwitch(canvas, x + width - 28f, y + (height - SWITCH_HEIGHT) / 2f,
                state.animateTo(setting.isOn() ? 1.0 : 0.0, Theme.SWITCH_MS));
    }

    @Override
    public boolean mouseClicked(float mouseX, float mouseY, int button) {
        if (button != 0 || !contains(mouseX, mouseY)) {
            return false;
        }
        setting.set(!setting.isOn());
        GuiSounds.play(setting.isOn() ? GuiSounds.Sound.ON : GuiSounds.Sound.OFF);
        return true;
    }

    /**
     * The reference's switch in the chosen style, {@link #SWITCH_WIDTH} by {@link #SWITCH_HEIGHT}, at {@code on}
     * 0 (off) to 1 (on). Pill and Square glow in the accent with a sheen toward the secondary accent, and the pill's
     * knob stretches mid-travel; Minimal is a thin line under a round knob. The accent is lifted until it reads on
     * the cards, and an on knob is white or dark ink, whichever stands out from it.
     */
    public static void paintSwitch(Canvas canvas, float x, float y, double on) {
        float t = (float) Math.max(0.0, Math.min(1.0, on));
        int accent = Colors.readable(Theme.accentAt(x), Theme.CARD, Theme.TEXT);
        if (Theme.switchStyle == Theme.SwitchStyle.MINIMAL) {
            canvas.roundedRect(x + 1f, y + 4f, SWITCH_WIDTH - 2f, 5f, 2.5f,
                    Colors.lerp(OFF_TRACK, Colors.withAlpha(accent, 0.55), t));
            float centerX = x + 6.5f + 11f * t;
            float centerY = y + SWITCH_HEIGHT / 2f;
            canvas.circle(centerX, centerY, 5.5f, Colors.lerp(0xFFE4E4E8, accent, t));
            canvas.circle(centerX, centerY, 2.31f, Colors.lerp(Colors.withAlpha(Theme.CARD, 0.6), 0xFFFFFFFF, t));
            return;
        }
        boolean square = Theme.switchStyle == Theme.SwitchStyle.SQUARE;
        float radius = square ? 2.5f : SWITCH_HEIGHT / 2f;
        if (t > 0.01f) {
            int glow = Colors.withAlpha(accent, (square ? 0.3 : 0.35) * t);
            Shapes.glow(canvas, x, y, SWITCH_WIDTH, SWITCH_HEIGHT, radius, 5f, glow, glow);
        }
        canvas.roundedRect(x, y, SWITCH_WIDTH, SWITCH_HEIGHT, radius, Colors.lerp(OFF_TRACK, accent, t));
        if (t > 0.01f) {
            Shapes.roundedGradient(canvas, x, y, SWITCH_WIDTH, SWITCH_HEIGHT, radius,
                    Colors.withAlpha(Theme.ACCENT_SECONDARY, 0.0), Colors.withAlpha(Theme.ACCENT_SECONDARY, 0.55 * t));
        }
        if (t < 0.999f) {
            Shapes.rim(canvas, x, y, SWITCH_WIDTH, SWITCH_HEIGHT, radius, Colors.multiplyAlpha(Theme.RIM_TOP, 1f - t),
                    Colors.multiplyAlpha(Theme.RIM_BOTTOM, 1f - t));
        }
        int onKnob = Colors.contrast(0xFFFFFFFF, accent) >= 2.2 ? 0xFFFFFFFF : Theme.INK_DARK;
        float stretch = square ? 0f : 3.15f * (1f - Math.abs(t * 2f - 1f));
        float knobWidth = 9f + stretch;
        float knobX = x + 2f + 11f * t - stretch * t;
        float knobRadius = square ? 1.5f : 4.5f;
        Shapes.glow(canvas, knobX, y + 2f, knobWidth, 9f, knobRadius, 3f, 0x48000000, 0x5A000000);
        canvas.roundedRect(knobX, y + 2f, knobWidth, 9f, knobRadius, Colors.lerp(OFF_KNOB, onKnob, t));
    }
}
