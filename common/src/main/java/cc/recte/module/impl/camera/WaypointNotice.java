package cc.recte.module.impl.camera;

import cc.recte.gui.anim.Easing;
import cc.recte.platform.FontRole;
import cc.recte.platform.Fonts;
import cc.recte.platform.Renderer;
import cc.recte.theme.Colors;
import cc.recte.theme.Theme;

/**
 * A message in the top right corner of the HUD for four seconds, as the reference client confirms a waypoint added
 * by key: a title, then a detail in the accent color, or amber for a warning. It drops in and fades out.
 */
public final class WaypointNotice {
    private static final FontRole FONT = FontRole.MEDIUM;
    private static final long SHOW_NANOS = 4_000_000_000L;
    private static final long ENTER_NANOS = 330_000_000L;
    private static final long EXIT_NANOS = 280_000_000L;
    private static final int BACKGROUND = 0xDC0A0A0C;
    private static final int WARNING = 0xFFF0C986;
    private static final float HEIGHT = 22;
    private static final float RADIUS = 7;
    private static final float PADDING = 10;
    private static final float GAP = 4;
    private static final float MARGIN = 6;
    private static final float DROP = 8;

    private String title = "";
    private String detail = "";
    private boolean warning;
    private long shownAt;
    private boolean showing;

    public void show(String title, String detail, boolean warning, long nanos) {
        this.title = title;
        this.detail = detail;
        this.warning = warning;
        shownAt = nanos;
        showing = true;
    }

    public void render(Renderer renderer, Fonts fonts, int screenWidth, long nanos) {
        if (!showing) {
            return;
        }
        long age = nanos - shownAt;
        if (age > SHOW_NANOS + EXIT_NANOS) {
            showing = false;
            return;
        }
        double enter = Easing.BACK_OUT.apply((double) age / ENTER_NANOS);
        double opacity = age > SHOW_NANOS ? 1 - Easing.SINE_OUT.apply((double) (age - SHOW_NANOS) / EXIT_NANOS) : 1;
        float titleWidth = fonts.width(FONT, title);
        float width = PADDING + titleWidth + GAP + fonts.width(FONT, detail) + PADDING;
        float x = screenWidth - MARGIN - width;
        float y = MARGIN - (float) (1 - enter) * DROP;
        renderer.roundedRect(x, y, width, HEIGHT, RADIUS, Colors.multiplyAlpha(BACKGROUND, opacity));
        float textY = y + (HEIGHT - fonts.lineHeight(FONT)) / 2;
        renderer.text(FONT, title, x + PADDING, textY, Colors.multiplyAlpha(Theme.TEXT, opacity), false);
        renderer.text(FONT, detail, x + PADDING + titleWidth + GAP, textY,
                Colors.multiplyAlpha(warning ? WARNING : Theme.accent(), opacity), false);
    }
}
