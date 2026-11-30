package cc.recte.module.impl.overlay;

import cc.recte.platform.ItemView;

import java.util.List;

/** The 27 main inventory slots above the hotbar, in a 9 by 3 grid. */
public final class InventoryPanel {
    static final int WIDTH = 207;
    private static final int HEADER_HEIGHT = 20;
    private static final int RADIUS = 7;
    private static final float TITLE_SIZE = 11;
    private static final int COLUMNS = 9;
    private static final int CELL = 21;
    private static final int PITCH = 22;
    private static final int EMPTY_CELL = 0x1AFFFFFF;
    private static final int FILLED_CELL = 0x2EFFFFFF;

    private InventoryPanel() {
    }

    /** The slots in order, null where empty: 27 of them, the inventory without its hotbar. */
    public static void draw(HudCanvas canvas, List<ItemView> slots, boolean header) {
        int gridTop = header ? 24 : 5;
        canvas.place(HudElement.INVENTORY, WIDTH, gridTop + 70);
        canvas.frame(0, 0, WIDTH, gridTop + 70, RADIUS, header ? HEADER_HEIGHT : 0, "Inventory", TITLE_SIZE,
                HudIcons::panelsTopLeft);
        for (int i = 0; i < slots.size(); i++) {
            float x = 5 + i % COLUMNS * PITCH;
            float y = gridTop + i / COLUMNS * PITCH;
            ItemView item = slots.get(i);
            canvas.roundedRect(x, y, CELL, CELL, 3, item == null ? EMPTY_CELL : FILLED_CELL);
            if (item != null) {
                canvas.item(item, x + 0.5f, y + 0.5f, 20);
            }
        }
    }
}
