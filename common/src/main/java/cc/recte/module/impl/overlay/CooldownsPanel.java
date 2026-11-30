package cc.recte.module.impl.overlay;

import cc.recte.platform.ItemView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Items waiting out a use cooldown, such as ender pearls, with the time left. */
public final class CooldownsPanel {
    private static final String TITLE = "Cooldowns";
    private static final int HEADER_HEIGHT = 32;
    private static final int RADIUS = 12;
    private static final int ROWS_TOP = 39;
    private static final int ROW_HEIGHT = 23;
    private static final int MIN_WIDTH = 168;
    private static final int MAX_ROW_WIDTH = 300;
    private static final int ICON = 16;
    private static final float TEXT_SIZE = 13;
    /** The items "Combat" keeps. */
    private static final Set<String> COMBAT_ITEMS = new HashSet<String>(Arrays.asList("minecraft:ender_pearl",
            "minecraft:chorus_fruit", "minecraft:golden_apple", "minecraft:enchanted_golden_apple", "minecraft:shield"));

    public static final class Row {
        final ItemView item;
        final String time;

        Row(ItemView item, String time) {
            this.item = item;
            this.time = time;
        }
    }

    private CooldownsPanel() {
    }

    /**
     * One row per item id on cooldown, the first stack found winning. The time is the reference's: three times the
     * share of the cooldown left, in "seconds", whatever the cooldown's real length.
     */
    public static List<Row> rows(List<ItemView> items, boolean combatOnly) {
        Map<String, Row> rows = new LinkedHashMap<String, Row>();
        for (ItemView item : items) {
            if (item == null || item.cooldown() <= 0 || rows.containsKey(item.id())
                    || combatOnly && !COMBAT_ITEMS.contains(item.id())) {
                continue;
            }
            rows.put(item.id(), new Row(item, time(item.cooldown())));
        }
        return new ArrayList<Row>(rows.values());
    }

    /** A preview row, for the editor while nothing is on cooldown. */
    public static Row sample(ItemView item, float cooldown) {
        return new Row(item, time(cooldown));
    }

    private static String time(float cooldown) {
        return String.format(Locale.ROOT, "%.1fs", cooldown * 3.0);
    }

    /** A sample row's item may be null when this version cannot preview it; the name then reads "Ender Pearl". */
    public static void draw(HudCanvas canvas, List<Row> rows) {
        int width = MIN_WIDTH;
        for (Row row : rows) {
            width = Math.max(width, Math.min(MAX_ROW_WIDTH, canvas.textWidth(name(row), TEXT_SIZE)
                    + canvas.textWidth(row.time, TEXT_SIZE) + 64));
        }
        int height = 48 + ROW_HEIGHT * rows.size();
        canvas.place(HudElement.COOLDOWNS, width, height);
        canvas.frame(0, 0, width, height, RADIUS, HEADER_HEIGHT, TITLE, TEXT_SIZE, HudIcons::gauge);
        float y = ROWS_TOP;
        for (Row row : rows) {
            if (row.item != null) {
                canvas.item(row.item, 12, y + 3, ICON);
            }
            int timeWidth = canvas.textWidth(row.time, TEXT_SIZE);
            String label = canvas.ellipsize(name(row), TEXT_SIZE, width - 12 - (timeWidth + 8) - 34);
            canvas.text(label, 34, y, ROW_HEIGHT, TEXT_SIZE, HudCanvas.LABEL);
            canvas.text(row.time, width - 12 - timeWidth, y, ROW_HEIGHT, TEXT_SIZE, HudCanvas.LABEL);
            y += ROW_HEIGHT;
        }
    }

    private static String name(Row row) {
        return row.item == null ? "Ender Pearl" : row.item.name();
    }
}
