package cc.recte.gui.click;

/**
 * Where the click GUI's panels go, in units, as the reference lays them out: a sidebar, the module window beside
 * it, and the inspector, which on wide screens is a third panel the window slides aside for and on narrow ones
 * takes the module list's place inside the window.
 */
final class ClickGuiLayout {
    static final int SIDEBAR_WIDTH = 124;
    static final int SIDEBAR_GAP = 10;
    static final int INSPECTOR_WIDTH = 224;
    /** Screens at least this many units wide show the inspector beside the window. */
    static final int WIDE_MIN_WIDTH = 766;
    static final int CARD_HEIGHT = 28;
    static final int CARD_PITCH = 34;
    static final int CARD_GAP = 8;
    private static final int MARGIN = 8;
    private static final int PANEL_GAP = 12;

    /** The module window, right of the sidebar. */
    final int left;
    final int top;
    final int width;
    final int height;
    final int contentX;
    final int right;
    final int bodyTop;
    final int bottom;
    /** Left edge of the inspector: its own panel when {@link #wide}, else the window's content edge. */
    final int inspectorX;
    final boolean wide;

    private ClickGuiLayout(int left, int top, int width, int height, int inspectorX, boolean wide) {
        this.left = left;
        this.top = top;
        this.width = width;
        this.height = height;
        this.contentX = left + 12;
        this.right = left + width - 10;
        this.bodyTop = top + 50;
        this.bottom = top + height - 44;
        this.inspectorX = inspectorX;
        this.wide = wide;
    }

    /** {@code inspectorProgress} runs 0 to 1 as the inspector opens; the window reaches its side spot halfway. */
    static ClickGuiLayout calculate(int screenWidth, int screenHeight, double inspectorProgress) {
        int sidebar = SIDEBAR_WIDTH + SIDEBAR_GAP;
        boolean wide = screenWidth >= WIDE_MIN_WIDTH;
        int total = wide
                ? Math.min(sidebar + 566, screenWidth - 2 * MARGIN - PANEL_GAP - INSPECTOR_WIDTH)
                : Math.min(sidebar + 476, screenWidth - 2 * MARGIN);
        total = Math.max(sidebar + 1, total);
        int height = Math.max(1, Math.min(408, screenHeight - 16));
        int centered = Math.max(MARGIN, (screenWidth - total) / 2);
        int besideInspector = Math.max(MARGIN, (screenWidth - total - PANEL_GAP - (wide ? INSPECTOR_WIDTH : 0)) / 2);
        double slide = Math.max(0.0, Math.min(1.0, inspectorProgress * 2.0));
        int windowX = wide ? centered + (int) Math.round((besideInspector - centered) * slide) : centered;
        int left = windowX + sidebar;
        int inspectorX = wide ? besideInspector + total + PANEL_GAP : left + 12;
        return new ClickGuiLayout(left, (screenHeight - height) / 2, total - sidebar, height, inspectorX, wide);
    }

    int sidebarX() {
        return left - SIDEBAR_GAP - SIDEBAR_WIDTH;
    }

    int navigationTop() {
        return top + 54;
    }

    int navigationBottom() {
        return top + height - 48;
    }

    /** Height of each sidebar item, shared out between 22 and 28 units. */
    int navigationPitch(int items) {
        if (items <= 0) {
            return 28;
        }
        return Math.max(22, Math.min(28, (navigationBottom() - navigationTop() - 10) / items));
    }

    int cardRight() {
        return right - 10;
    }

    int columns() {
        return cardRight() - contentX >= 340 ? 2 : 1;
    }

    int cardWidth() {
        return Math.max(1, (cardRight() - contentX - (columns() - 1) * CARD_GAP) / columns());
    }

    /** Height of the card grid for {@code cards} cards, from its first row's top to below its last. */
    int gridHeight(int cards) {
        return (cards + columns() - 1) / columns() * CARD_PITCH;
    }

    /** The inspector's right edge: its panel's in wide layouts, the window content's otherwise. */
    int inspectorRight() {
        return wide ? inspectorX + INSPECTOR_WIDTH : right;
    }
}
