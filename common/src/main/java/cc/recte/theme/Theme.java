package cc.recte.theme;

/**
 * The reference GUI's dark theme as it looks by default: its neutral light-grey accent (which leaves the palette's
 * accent tinting a no-op), window opacity 0.88 and 100% corner rounding. Sizes are click GUI units; durations are
 * milliseconds.
 */
public final class Theme {
    public static final int ACCENT = 0xFFEAEAEA;
    public static final int ACCENT_SECONDARY = 0xFFA0A0A0;

    /** Window and sidebar glass, with the window opacity applied. */
    public static final int WINDOW = 0xE0111115;
    /** Deepest surface; the base of switch tracks. */
    public static final int SURFACE_DEEPEST = 0xFF08080B;
    public static final int CARD = 0xFF101013;
    public static final int CARD_HOVER = 0xFF141417;
    public static final int RAISED = 0xFF16161A;
    /** Strong borders and slider rims. */
    public static final int BORDER = 0xFF242429;
    public static final int RIM_TOP = 0x17FFFFFF;
    /** Lower rims and hairlines. */
    public static final int RIM_BOTTOM = 0x0AFFFFFF;
    /** Top rim of the window, sidebar and inspector: {@link #RIM_TOP} lifted toward the accent. */
    public static final int PANEL_RIM_TOP = Colors.lerp(RIM_TOP, Colors.withAlpha(ACCENT, 0.5), 0.65 * 0.4);
    public static final int TEXT = 0xFFF5F5F7;
    public static final int TEXT_SECONDARY = 0xFF8E8E98;
    public static final int TEXT_MUTED = 0xFF62626B;
    public static final int SHADOW = 0x73000000;
    /** Warnings and destructive actions, such as "Join a world to edit the HUD." and Delete. */
    public static final int DANGER = 0xFFFF9EAD;
    /** Dark ink for marks on light controls, such as the knob of a switch that is on. */
    public static final int INK_DARK = 0xFF19191C;

    public static final float RADIUS_CONTROL = 6f;
    public static final float RADIUS_POPUP = 10f;
    public static final float RADIUS_WINDOW = 18f;

    public static final int PRESS_MS = 100;
    public static final int HOVER_MS = 160;
    public static final int ROW_HOVER_MS = 150;
    public static final int SWITCH_MS = 180;
    public static final int SLIDER_MS = 160;
    public static final int POPUP_MS = 160;
    public static final int SCROLL_MS = 150;
    public static final int TAB_MS = 220;
    public static final int INSPECTOR_MS = 270;
    public static final int OPEN_MS = 280;

    /** Height of a setting row. */
    public static final int ROW_HEIGHT = 26;
    /** Scroll distance of one mouse-wheel notch in lists. */
    public static final int SCROLL_STEP = 27;

    private Theme() {
    }
}
