package cc.recte.module.impl.overlay;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The enabled modules near the top-right corner: a titled card whose rows open and close as modules toggle, or a
 * stepped stack of rows against the nearer screen edge. Drawn at 0.7 GUI pixels per unit, less if it would not fit.
 */
public final class ModuleList {
    private static final float SCALE = 0.7f;
    /** Fractions of the free space left of and above the element. */
    private static final float ANCHOR_X = 0.98f;
    private static final float ANCHOR_Y = 0.06f;
    /** Screen margin kept when the list has to shrink to fit. */
    private static final int FIT_MARGIN = 16;
    /** Screen height, in GUI pixels, columns leave free before they wrap. */
    private static final int SCREEN_INSET = 24;
    private static final float TEXT_SIZE = 13;
    private static final int TEXT = 0xFFECECEC;

    private static final String TITLE = "Modules";
    private static final int CARD = 0xDC0A0A0C;
    private static final int DIVIDER = 0x283C3C46;
    private static final int MUTED = 0xFF8A8A94;
    private static final int CARD_MIN_WIDTH = 132;
    private static final int CARD_RADIUS = 12;
    private static final int HEADER_HEIGHT = 32;
    private static final int ROWS_TOP = 39;
    private static final int BOTTOM_PADDING = 9;
    private static final int CARD_ROW_HEIGHT = 19;
    private static final int PADDING = 12;
    private static final int COLUMN_GAP = 14;
    private static final int ICON = 14;
    private static final int COUNT_GAP = 6;
    /** A closing row is dropped once it fades below this. */
    private static final float CLOSED = 0.05f;
    /** Each frame at 60 fps closes this share of the distance to a row's target. */
    private static final double FADE_PER_FRAME = 0.15;

    private static final int ROW_HEIGHT = 17;
    private static final int ROW_PADDING = 12;
    private static final int ROW_COLUMN_GAP = 8;
    private static final int MIN_ROW_WIDTH = 20;
    private static final int MIN_ROWS_HEIGHT = 20;

    /** How open each card row is, 0 to 1, by module name; holds closing rows until they are gone. */
    private final Map<String, Float> openness = new HashMap<String, Float>();
    private long lastCardNanos;

    /** Forgets the row animations, so the next card opens its rows from closed. */
    public void reset() {
        openness.clear();
        lastCardNanos = 0;
    }

    public void drawCard(HudCanvas canvas, List<String> enabled, int screenWidth, int screenHeight, long nanos) {
        advance(enabled, nanos);
        List<String> names = new ArrayList<String>(openness.keySet());
        Collections.sort(names, String.CASE_INSENSITIVE_ORDER);
        int perColumn = cardRowsPerColumn(screenHeight);
        int columns = (names.size() + perColumn - 1) / perColumn;
        int columnWidth = 0;
        for (String name : names) {
            columnWidth = Math.max(columnWidth, canvas.textWidth(name, TEXT_SIZE));
        }
        String count = String.valueOf(enabled.size());
        int headerWidth = PADDING + canvas.textWidth(TITLE, TEXT_SIZE) + PADDING + canvas.textWidth(count, TEXT_SIZE)
                + COUNT_GAP + ICON + PADDING;
        int rowsWidth = 2 * PADDING + columns * columnWidth + Math.max(0, columns - 1) * COLUMN_GAP;
        int width = Math.max(CARD_MIN_WIDTH, Math.max(headerWidth, rowsWidth));
        float tallestColumn = 0;
        for (int column = 0; column < columns; column++) {
            float columnHeight = 0;
            for (String name : column(names, column, perColumn)) {
                columnHeight += CARD_ROW_HEIGHT * openness.get(name);
            }
            tallestColumn = Math.max(tallestColumn, columnHeight);
        }
        int height = (int) Math.ceil(ROWS_TOP + tallestColumn + BOTTOM_PADDING);
        place(canvas, width, height, screenWidth, screenHeight);

        canvas.roundedRect(0, 0, width, height, CARD_RADIUS, CARD);
        canvas.pushClip(0, 0, width, HEADER_HEIGHT);
        canvas.roundedRect(0, 0, width, height, CARD_RADIUS, HudCanvas.TILE);
        canvas.popClip();
        canvas.glow(0, 0, width, height, CARD_RADIUS);
        canvas.sweep(0, 0, width, height, CARD_RADIUS);
        canvas.roundedRect(2, HEADER_HEIGHT, width - 4, 1, 0.5f, DIVIDER);
        canvas.text(TITLE, PADDING, 0, HEADER_HEIGHT, TEXT_SIZE, TEXT);
        canvas.text(count, width - PADDING - ICON - COUNT_GAP - canvas.textWidth(count, TEXT_SIZE), 0, HEADER_HEIGHT,
                TEXT_SIZE, MUTED);
        drawListIcon(canvas, width - PADDING - ICON, (HEADER_HEIGHT - ICON) / 2f);

        int clipWidth = columns == 1 ? width - 2 * PADDING : columnWidth;
        for (int column = 0; column < columns; column++) {
            float x = PADDING + column * (columnWidth + COLUMN_GAP);
            float y = ROWS_TOP;
            for (String name : column(names, column, perColumn)) {
                float open = openness.get(name);
                float rowHeight = CARD_ROW_HEIGHT * open;
                float top = (float) Math.floor(y);
                canvas.pushClip(x, top, clipWidth, (float) Math.ceil(y + rowHeight) - top);
                canvas.text(name, x, y, rowHeight, TEXT_SIZE, Colors.scaleAlpha(TEXT, open));
                canvas.popClip();
                y += rowHeight;
            }
        }
    }

    public void drawRows(HudCanvas canvas, List<String> enabled, int screenWidth, int screenHeight) {
        int[] textWidths = new int[enabled.size()];
        final Map<String, Integer> widthByName = new HashMap<String, Integer>();
        for (String name : enabled) {
            widthByName.put(name, canvas.textWidth(name, TEXT_SIZE));
        }
        List<String> names = new ArrayList<String>(enabled);
        Collections.sort(names, new Comparator<String>() {
            @Override
            public int compare(String a, String b) {
                int byWidth = Integer.compare(widthByName.get(b), widthByName.get(a));
                return byWidth != 0 ? byWidth : a.compareTo(b);
            }
        });
        int rowWidth = MIN_ROW_WIDTH;
        for (int i = 0; i < names.size(); i++) {
            textWidths[i] = widthByName.get(names.get(i));
            rowWidth = Math.max(rowWidth, textWidths[i] + ROW_PADDING);
        }
        int perColumn = Math.max(1, (int) ((screenHeight - SCREEN_INSET) / SCALE / ROW_HEIGHT));
        int columns = Math.max(1, (names.size() + perColumn - 1) / perColumn);
        int width = columns * rowWidth + (columns - 1) * ROW_COLUMN_GAP;
        int height = Math.max(MIN_ROWS_HEIGHT, Math.min(perColumn, names.size()) * ROW_HEIGHT);
        int left = place(canvas, width, height, screenWidth, screenHeight);
        boolean againstRight = left + Math.round(width * canvas.scale()) / 2 > screenWidth / 2;
        int fade = Colors.lerp(Accent.PRIMARY, 0xFFFFFFFF, 0.45);

        for (int i = 0; i < names.size(); i++) {
            int column = i / perColumn;
            float y = (i % perColumn) * ROW_HEIGHT;
            int pillWidth = textWidths[i] + ROW_PADDING;
            float columnOffset = column * (rowWidth + ROW_COLUMN_GAP);
            float pillRight = againstRight ? width - columnOffset : columnOffset + pillWidth;
            float pillLeft = pillRight - pillWidth;
            canvas.rect(pillLeft, y, pillWidth, ROW_HEIGHT, HudCanvas.TILE);
            canvas.rowGlow(pillLeft, y, pillWidth, ROW_HEIGHT, againstRight);
            canvas.sweep(pillLeft, y, pillWidth, ROW_HEIGHT, 0);
            canvas.verticalGradient(againstRight ? pillRight - 2 : pillLeft, y, 2, ROW_HEIGHT, Accent.PRIMARY, fade);
            canvas.text(names.get(i), pillLeft + (againstRight ? 5 : 7), y, ROW_HEIGHT, TEXT_SIZE, Accent.PRIMARY);
        }
    }

    /** Opens rows of enabled modules and closes the others, at a rate independent of the frame rate. */
    private void advance(List<String> enabled, long nanos) {
        double seconds = lastCardNanos == 0 ? 1 / 60.0 : (nanos - lastCardNanos) / 1e9;
        lastCardNanos = nanos;
        double step = 1 - Math.pow(1 - FADE_PER_FRAME, Math.max(0, Math.min(0.25, seconds)) * 60);
        Set<String> open = new HashSet<String>(enabled);
        for (Iterator<Map.Entry<String, Float>> it = openness.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<String, Float> row = it.next();
            if (open.contains(row.getKey())) {
                continue;
            }
            float closing = (float) (row.getValue() * (1 - step));
            if (closing <= CLOSED) {
                it.remove();
            } else {
                row.setValue(closing);
            }
        }
        for (String name : enabled) {
            Float current = openness.get(name);
            float from = current == null ? 0 : current;
            openness.put(name, (float) (from + (1 - from) * step));
        }
    }

    /** Rows per card column before the card grows another column. */
    static int cardRowsPerColumn(int screenHeight) {
        return Math.max(1, (int) ((screenHeight - SCREEN_INSET) / SCALE - ROWS_TOP - BOTTOM_PADDING) / CARD_ROW_HEIGHT);
    }

    private static List<String> column(List<String> names, int column, int perColumn) {
        return names.subList(column * perColumn, Math.min(names.size(), (column + 1) * perColumn));
    }

    /** Anchors the element, shrunk to fit the screen; returns its left edge in GUI pixels. */
    private static int place(HudCanvas canvas, int width, int height, int screenWidth, int screenHeight) {
        double fit = Math.min((screenWidth - FIT_MARGIN) / (double) width, (screenHeight - FIT_MARGIN) / (double) height);
        float scale = (float) Math.min(SCALE, Math.max(0.1, Math.min(4, fit)));
        int x = Math.round(ANCHOR_X * Math.max(0, screenWidth - Math.round(width * scale)));
        int y = Math.round(ANCHOR_Y * Math.max(0, screenHeight - Math.round(height * scale)));
        canvas.place(x, y, scale);
        return x;
    }

    /** Lucide's "list": three dots, each before a line, on a 24-unit grid with 2-unit round strokes. */
    private static void drawListIcon(HudCanvas canvas, float x, float y) {
        float unit = ICON / 24f;
        for (int row = 0; row < 3; row++) {
            float top = y + (5 + 6 * row) * unit;
            canvas.roundedRect(x + 2 * unit, top, 2 * unit, 2 * unit, unit, Accent.PRIMARY);
            canvas.roundedRect(x + 7 * unit, top, 15 * unit, 2 * unit, unit, Accent.PRIMARY);
        }
    }
}
