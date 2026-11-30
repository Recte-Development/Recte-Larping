package cc.recte.module.impl.overlay;

import cc.recte.platform.EffectView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The player's status effects with their icons and time left; ended effects fade out. */
public final class PotionsPanel {
    private static final String TITLE = "Potions";
    private static final int HEADER_HEIGHT = 32;
    private static final int RADIUS = 12;
    private static final int ROWS_TOP = 39;
    private static final int ROW_HEIGHT = 23;
    private static final int MIN_WIDTH = 168;
    private static final int ICON = 15;
    private static final float TEXT_SIZE = 13;
    private static final String INFINITE = "∞";

    private final RowFades<String> fades = new RowFades<String>();
    /** The last row seen for each effect, drawn while it fades out after the effect ends. */
    private final Map<String, Row> lastRows = new HashMap<String, Row>();

    public static final class Row {
        final String label;
        final String time;
        /** Null for a sample whose icon this version cannot draw. */
        final EffectView effect;

        Row(String label, String time, EffectView effect) {
            this.label = label;
            this.time = time;
            this.effect = effect;
        }

        public static Row of(EffectView effect) {
            return new Row(label(effect.name(), effect.amplifier()), time(effect.durationTicks()), effect);
        }

        /** A preview row, for the editor while the player has no effects. */
        public static Row sample(String name, int amplifier, int durationTicks, EffectView effect) {
            return new Row(label(name, amplifier), time(durationTicks), effect);
        }
    }

    /** "Speed 2" for level II: the reference counts levels in numerals. */
    static String label(String name, int amplifier) {
        return amplifier > 0 ? name + " " + (amplifier + 1) : name;
    }

    /** Minutes and seconds, minutes uncapped; infinite effects show the infinity sign. */
    static String time(int durationTicks) {
        if (durationTicks < 0) {
            return INFINITE;
        }
        int seconds = durationTicks / 20;
        return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }

    public void reset() {
        fades.reset();
        lastRows.clear();
    }

    /** Effects keep their row by name; the editor shows rows without fading. */
    public void draw(HudCanvas canvas, List<Row> rows, long nanos, boolean instant) {
        List<String> wanted = new ArrayList<String>();
        for (Row row : rows) {
            wanted.add(row.label);
            lastRows.put(row.label, row);
        }
        fades.advance(wanted, nanos, instant);
        lastRows.keySet().retainAll(fades.keys());
        final Map<Row, Integer> widths = new HashMap<Row, Integer>();
        List<Row> shown = new ArrayList<Row>();
        int width = Math.max(MIN_WIDTH, canvas.textWidth(TITLE, TEXT_SIZE) + 52);
        float rowsHeight = 0;
        for (Row row : lastRows.values()) {
            float alpha = fades.alpha(row.label);
            if (alpha <= RowFades.HIDDEN) {
                continue;
            }
            int rowWidth = 91 + canvas.textWidth(">", TEXT_SIZE) + canvas.textWidth(row.label, TEXT_SIZE)
                    + canvas.textWidth(row.time, TEXT_SIZE);
            widths.put(row, rowWidth);
            shown.add(row);
            width = Math.max(width, rowWidth);
            rowsHeight += ROW_HEIGHT * alpha;
        }
        Collections.sort(shown, new Comparator<Row>() {
            @Override
            public int compare(Row a, Row b) {
                int byWidth = Integer.compare(widths.get(b), widths.get(a));
                return byWidth != 0 ? byWidth : a.label.compareTo(b.label);
            }
        });
        int height = (int) Math.ceil(48 + rowsHeight);
        canvas.place(HudElement.EFFECTS, width, height);
        canvas.frame(0, 0, width, height, RADIUS, HEADER_HEIGHT, TITLE, TEXT_SIZE, HudIcons::flaskConical);

        float y = ROWS_TOP;
        for (Row row : shown) {
            float alpha = fades.alpha(row.label);
            float top = y;
            float rowHeight = (float) Math.ceil(ROW_HEIGHT * alpha);
            y += ROW_HEIGHT * alpha;
            canvas.pushClip(0, top, width, rowHeight);
            if (row.effect != null) {
                canvas.effectIcon(row.effect, 12, top + (rowHeight - ICON) / 2, ICON);
            }
            canvas.text(row.label, 34, top, rowHeight, TEXT_SIZE, Colors.scaleAlpha(HudCanvas.LABEL, alpha));
            canvas.text(row.time, width - 12 - canvas.textWidth(row.time, TEXT_SIZE), top, rowHeight, TEXT_SIZE,
                    Colors.scaleAlpha(HudCanvas.VALUE, alpha));
            canvas.popClip();
        }
    }
}
