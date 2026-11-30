package cc.recte.module.impl.overlay;

import cc.recte.theme.Theme;
import java.util.ArrayList;
import java.util.List;

/** Modules with a keybind and their keys, the enabled ones in the accent color. */
public final class KeybindsPanel {
    private static final String TITLE = "KeyBinds";
    private static final int HEADER_HEIGHT = 32;
    private static final int RADIUS = 12;
    private static final int ROWS_TOP = 39;
    private static final int ROW_HEIGHT = 22;
    private static final int MIN_WIDTH = 168;
    private static final int KEY_PILL_HEIGHT = 17;
    private static final float TEXT_SIZE = 13;
    private static final int KEY_PILL = 0xB4000000;
    private static final int IDLE_LABEL = 0xA6ECECEC;

    private final RowFades<String> fades = new RowFades<String>();

    public static final class Row {
        final String module;
        final String key;
        final boolean enabled;
        /** Shown, rather than fading out: every bound module, or only enabled ones under Active Only. */
        final boolean wanted;

        public Row(String module, String key, boolean enabled, boolean wanted) {
            this.module = module;
            this.key = key;
            this.enabled = enabled;
            this.wanted = wanted;
        }
    }

    public void reset() {
        fades.reset();
    }

    /** Draws the rows in the order given, which is the module registry's; the editor shows them without fading. */
    public void draw(HudCanvas canvas, List<Row> rows, long nanos, boolean instant) {
        List<String> wanted = new ArrayList<String>();
        for (Row row : rows) {
            if (row.wanted) {
                wanted.add(row.module);
            }
        }
        fades.advance(wanted, nanos, instant);
        int width = Math.max(MIN_WIDTH, canvas.textWidth(TITLE, TEXT_SIZE) + 52);
        float rowsHeight = 0;
        List<Row> shown = new ArrayList<Row>();
        for (Row row : rows) {
            float alpha = fades.alpha(row.module);
            if (alpha > RowFades.HIDDEN) {
                shown.add(row);
                width = Math.max(width, canvas.textWidth(row.module, TEXT_SIZE) + canvas.textWidth(row.key, TEXT_SIZE) + 54);
                rowsHeight += ROW_HEIGHT * alpha;
            }
        }
        int height = (int) Math.ceil(48 + rowsHeight);
        canvas.place(HudElement.KEYBINDS, width, height);
        canvas.frame(0, 0, width, height, RADIUS, HEADER_HEIGHT, TITLE, TEXT_SIZE, HudIcons::keyboard);

        float y = ROWS_TOP;
        for (Row row : shown) {
            float alpha = fades.alpha(row.module);
            float top = y;
            float rowHeight = (float) Math.ceil(ROW_HEIGHT * alpha);
            y += ROW_HEIGHT * alpha;
            int keyWidth = canvas.textWidth(row.key, TEXT_SIZE);
            float keyX = width - 12 - keyWidth;
            canvas.pushClip(0, top, width, rowHeight);
            canvas.roundedRect(keyX - 6, top + (rowHeight - KEY_PILL_HEIGHT) / 2, keyWidth + 12, KEY_PILL_HEIGHT, 4,
                    Colors.scaleAlpha(KEY_PILL, alpha));
            String label = canvas.ellipsize(row.module, TEXT_SIZE, keyX - 12 - 14);
            canvas.text(label, 12, top, rowHeight, TEXT_SIZE,
                    Colors.scaleAlpha(row.enabled ? Theme.accent() : IDLE_LABEL, alpha));
            canvas.text(row.key, keyX, top, rowHeight, TEXT_SIZE, Colors.scaleAlpha(HudCanvas.VALUE, alpha));
            canvas.popClip();
        }
    }
}
