package cc.recte.gui.menu;

/**
 * The main menu's geometry for a screen height, as the reference computes it: a logo-and-wordmark lockup over a
 * column of large primary rows, a group of smaller secondary rows and a small quit row, with sizes stepping down
 * on short screens. The reference has three primary and two secondary rows; the counts here vary with the
 * buttons a version offers.
 */
final class MenuLayout {
    final int width;
    final int height;
    final int rowHeight;
    final int menuWidth;
    final int menuY;
    final int logoSize;
    final int wordmarkWidth;
    private final int primaryRows;

    private MenuLayout(int width, int height, int rowHeight, int menuY, int logoSize, int wordmarkWidth,
                       int primaryRows) {
        this.width = width;
        this.height = height;
        this.rowHeight = rowHeight;
        this.menuWidth = menuWidth(width);
        this.menuY = menuY;
        this.logoSize = logoSize;
        this.wordmarkWidth = wordmarkWidth;
        this.primaryRows = primaryRows;
    }

    /** {@code wordmarkWidth} is the wordmark's width at brand scale 1. */
    static MenuLayout calculate(int width, int height, int wordmarkWidth, int primaryRows, int secondaryRows) {
        int rowHeight = rowHeight(height);
        int logoSize = height < 220 ? 16 : height < 300 ? 22 : height < 360 ? 30 : 38;
        int gap = gap(height);
        int lockup = logoSize + brandGap(height);
        int total = lockup + primaryRows * rowHeight + (primaryRows - 1) * gap + groupGap(height)
                + secondaryRows * rowHeight + (secondaryRows - 1) * gap + quitGap(height) + quitHeight(height);
        int top = Math.max(34, (height - total) / 2 - 4);
        return new MenuLayout(width, height, rowHeight, top + lockup, logoSize, Math.max(1, wordmarkWidth), primaryRows);
    }

    static int menuWidth(int screenWidth) {
        return Math.min(208, screenWidth - 40);
    }

    private static int rowHeight(int height) {
        return height < 220 ? 18 : height < 240 ? 20 : height < 300 ? 22 : 28;
    }

    private static int gap(int height) {
        return height < 220 ? 2 : 4;
    }

    private static int groupGap(int height) {
        return height < 220 ? 5 : height < 300 ? 8 : 12;
    }

    private static int quitGap(int height) {
        return height < 220 ? 4 : height < 300 ? 8 : 12;
    }

    private static int quitHeight(int height) {
        return height < 220 ? 14 : 18;
    }

    private static int brandGap(int height) {
        return height < 220 ? 8 : height < 300 ? 12 : 24;
    }

    float brandScale() {
        return height < 220 ? 1f : height < 300 ? 1.25f : 1.75f;
    }

    int lockupGap() {
        return Math.round(logoSize * 0.26f);
    }

    private int columnX() {
        return (width - menuWidth) / 2;
    }

    Box primary(int index) {
        return new Box(columnX(), menuY + index * (rowHeight + gap(height)), menuWidth, rowHeight);
    }

    private int secondaryTop() {
        return menuY + primaryRows * rowHeight + (primaryRows - 1) * gap(height) + groupGap(height);
    }

    Box secondary(int index) {
        return new Box(columnX(), secondaryTop() + index * (rowHeight + gap(height)), menuWidth, rowHeight);
    }

    /** The quit row, under {@code secondaryRows} secondary rows. */
    Box quit(int secondaryRows) {
        int y = secondaryTop() + secondaryRows * rowHeight + (secondaryRows - 1) * gap(height) + quitGap(height);
        return new Box(width / 2 - 50, y, 100, quitHeight(height));
    }

    private int scaledWordmarkWidth() {
        return (int) Math.ceil(wordmarkWidth * brandScale());
    }

    /** The logo square, left of the wordmark; the pair is centered over the column. */
    Box logo() {
        return new Box((width - logoSize - lockupGap() - scaledWordmarkWidth()) / 2, menuY - brandGap(height) - logoSize,
                logoSize, logoSize);
    }

    /** The wordmark's box, vertically centered on the logo. */
    Box title() {
        Box logo = logo();
        int titleHeight = (int) Math.ceil(9f * brandScale());
        return new Box(logo.x + logoSize + lockupGap(), logo.y + (logoSize - titleHeight) / 2, scaledWordmarkWidth(),
                titleHeight);
    }

    static final class Box {
        final int x;
        final int y;
        final int width;
        final int height;

        Box(int x, int y, int width, int height) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
        }

        boolean contains(float pointX, float pointY) {
            return pointX >= x && pointX < x + width && pointY >= y && pointY < y + height;
        }
    }
}
