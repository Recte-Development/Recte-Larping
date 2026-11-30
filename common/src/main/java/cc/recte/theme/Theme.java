package cc.recte.theme;

import java.util.Locale;

/**
 * The reference GUI's dark theme. The click GUI calls {@link #apply} each frame, which sets the accent, glass
 * opacity, corner rounding, open speed and control styles from the interface preferences. Until then the fields
 * hold the reference's defaults: a neutral light-grey accent (which leaves the palette's accent tinting a no-op),
 * window opacity 0.88 and 100% corner rounding. Sizes are click GUI units; durations are milliseconds.
 */
public final class Theme {
    public enum CardStyle {
        FILLED, OUTLINE, FLAT
    }

    public enum EnabledStyle {
        GLOW, TINT, TEXT, NONE
    }

    public enum SwitchStyle {
        PILL, SQUARE, MINIMAL
    }

    public enum SliderStyle {
        PILL, MINIMAL, CLASSIC
    }

    private static final int WINDOW_BASE = 0xE0111115;
    private static final int CARD_BASE = 0xFF101013;
    private static final int CARD_HOVER_BASE = 0xFF141417;
    private static final int RAISED_BASE = 0xFF16161A;
    /** The reference's default opacity, at which the window glass is {@link #WINDOW_BASE}. */
    private static final double DEFAULT_OPACITY = 0.67;

    /** The reference's default accent; {@link #accent} is the one the user chose. */
    public static final int ACCENT = 0xFFEAEAEA;
    private static int accent = ACCENT;
    public static int ACCENT_SECONDARY = 0xFFA0A0A0;
    /** 0.4 for a grey accent up to 1 for a fully saturated one; scales the window's accent rim, wash and glow. */
    public static double ACCENT_SATURATION = 0.4;

    /** Window and sidebar glass, with the window opacity applied. */
    public static int WINDOW = WINDOW_BASE;
    /** Deepest surface; the base of switch tracks. */
    public static final int SURFACE_DEEPEST = 0xFF08080B;
    public static int CARD = CARD_BASE;
    public static int CARD_HOVER = CARD_HOVER_BASE;
    public static int RAISED = RAISED_BASE;
    /** Strong borders and slider rims. */
    public static final int BORDER = 0xFF242429;
    public static final int RIM_TOP = 0x17FFFFFF;
    /** Lower rims and hairlines. */
    public static final int RIM_BOTTOM = 0x0AFFFFFF;
    /** Top rim of the window, sidebar and inspector: {@link #RIM_TOP} lifted toward the accent. */
    public static int PANEL_RIM_TOP = Colors.lerp(RIM_TOP, Colors.withAlpha(ACCENT, 0.5), 0.65 * ACCENT_SATURATION);
    public static final int TEXT = 0xFFF5F5F7;
    public static final int TEXT_SECONDARY = 0xFF8E8E98;
    public static final int TEXT_MUTED = 0xFF62626B;
    public static final int SHADOW = 0x73000000;
    /** Warnings and destructive actions, such as "Join a world to edit the HUD." and Delete. */
    public static final int DANGER = 0xFFFF9EAD;
    /** Dark ink for marks on light controls, such as the knob of a switch that is on. */
    public static final int INK_DARK = 0xFF19191C;

    public static float RADIUS_CONTROL = 6f;
    public static float RADIUS_POPUP = 10f;
    public static float RADIUS_WINDOW = 18f;
    public static float RADIUS_CARD = 10f;

    public static final int PRESS_MS = 100;
    public static final int HOVER_MS = 160;
    public static final int ROW_HOVER_MS = 150;
    public static final int SWITCH_MS = 180;
    public static final int SLIDER_MS = 160;
    public static final int POPUP_MS = 160;
    public static final int SCROLL_MS = 150;
    public static final int TAB_MS = 220;
    public static final int INSPECTOR_MS = 270;
    public static int OPEN_MS = 280;

    /** Height of a setting row. */
    public static final int ROW_HEIGHT = 26;
    /** Scroll distance of one mouse-wheel notch in lists. */
    public static final int SCROLL_STEP = 27;

    public static CardStyle cardStyle = CardStyle.FILLED;
    public static EnabledStyle enabledStyle = EnabledStyle.GLOW;
    public static SwitchStyle switchStyle = SwitchStyle.PILL;
    public static SliderStyle sliderStyle = SliderStyle.PILL;
    public static boolean accentGradient;
    public static boolean accentGlow = true;
    public static boolean ripple = true;
    public static boolean hoverLift = true;
    /** Corner rounding, 1 for the reference's radii; {@link #apply} scales the radius fields by it. */
    public static float rounding = 1f;
    /** The clock of the last {@link #apply}, for the animated accent gradient. */
    private static long millis;

    private Theme() {
    }

    /** Sets everything the interface preferences change; {@code nowMillis} drives the animated gradient. */
    public static void apply(InterfacePreferences preferences, long nowMillis) {
        millis = nowMillis;
        accent = preferences.primary.argb();
        ACCENT_SECONDARY = preferences.secondary.argb();
        accentGradient = preferences.gradient.isOn();
        ACCENT_SATURATION = 0.4 + 0.6 * Colors.toHsb(accent)[1];
        PANEL_RIM_TOP = Colors.lerp(RIM_TOP, Colors.withAlpha(accent, 0.5), 0.65 * ACCENT_SATURATION);
        CARD = tint(CARD_BASE, 0.11);
        CARD_HOVER = tint(CARD_HOVER_BASE, 0.11);
        RAISED = tint(RAISED_BASE, 0.2);
        double opacity = preferences.opacity.get() / DEFAULT_OPACITY;
        long alpha = Math.round(Math.min(255.0, Colors.alpha(WINDOW_BASE) * opacity));
        WINDOW = (int) alpha << 24 | tint(WINDOW_BASE, 0.09) & 0xFFFFFF;
        rounding = preferences.rounding.floatValue();
        RADIUS_CONTROL = 6f * rounding;
        RADIUS_POPUP = 10f * rounding;
        RADIUS_WINDOW = 18f * rounding;
        RADIUS_CARD = 10f * rounding;
        OPEN_MS = preferences.speed.intValue();
        cardStyle = CardStyle.valueOf(upper(preferences.cards.get()));
        enabledStyle = EnabledStyle.valueOf(upper(preferences.enabledCards.get()));
        switchStyle = SwitchStyle.valueOf(upper(preferences.switches.get()));
        sliderStyle = SliderStyle.valueOf(upper(preferences.sliders.get()));
        accentGlow = preferences.accentGlow.isOn();
        ripple = preferences.ripple.isOn();
        hoverLift = preferences.hoverLift.isOn();
    }

    private static String upper(String option) {
        return option.toUpperCase(Locale.ROOT);
    }

    /**
     * Shifts each channel of a dark surface by how far the accent's channel is from its luma, as the reference tints
     * its palette toward the accent; a grey accent changes nothing.
     */
    private static int tint(int base, double strength) {
        int red = (accent >> 16) & 0xFF;
        int green = (accent >> 8) & 0xFF;
        int blue = accent & 0xFF;
        double luma = 0.2126 * red + 0.7152 * green + 0.0722 * blue;
        int tinted = base & 0xFF000000;
        tinted |= shift((base >> 16) & 0xFF, red - luma, strength) << 16;
        tinted |= shift((base >> 8) & 0xFF, green - luma, strength) << 8;
        return tinted | shift(base & 0xFF, blue - luma, strength);
    }

    private static int shift(int channel, double offset, double strength) {
        return (int) Math.max(0, Math.min(255, channel + offset * strength));
    }

    /** The user's accent from the interface preferences, or {@link #ACCENT} until they are applied. */
    public static int accent() {
        return accent;
    }

    /** The accent at a horizontal position: with the animated gradient on, it drifts between the two accents. */
    public static int accentAt(float x) {
        if (!accentGradient) {
            return accent;
        }
        return Colors.lerp(accent, ACCENT_SECONDARY, 0.5 + 0.5 * Math.sin(millis / 800.0 + 0.008 * x));
    }
}
