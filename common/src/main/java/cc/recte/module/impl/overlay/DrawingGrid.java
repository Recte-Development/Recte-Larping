package cc.recte.module.impl.overlay;

import java.util.BitSet;

/**
 * The cells of a drawn crosshair: a 15 by 15 grid centered on the crosshair. Saved as 57 hex digits, four cells
 * per digit in row-major order with the first cell in the digit's highest bit, as the reference stores it.
 */
public final class DrawingGrid {
    public static final int SIZE = 15;
    public static final int CENTER = 7;
    private static final int CELLS = SIZE * SIZE;
    public static final int HEX_LENGTH = (CELLS + 3) / 4;

    public static final DrawingGrid EMPTY = new DrawingGrid(new BitSet(CELLS));
    /** A center dot and four arms of three cells, two cells out. */
    public static final DrawingGrid DEFAULT_CROSSHAIR = defaultCrosshair();

    private final BitSet cells;

    private DrawingGrid(BitSet cells) {
        this.cells = cells;
    }

    private static DrawingGrid defaultCrosshair() {
        BitSet cells = new BitSet(CELLS);
        cells.set(index(CENTER, CENTER));
        for (int out = 2; out <= 4; out++) {
            cells.set(index(CENTER - out, CENTER));
            cells.set(index(CENTER + out, CENTER));
            cells.set(index(CENTER, CENTER - out));
            cells.set(index(CENTER, CENTER + out));
        }
        return new DrawingGrid(cells);
    }

    private static int index(int column, int row) {
        if (column < 0 || row < 0 || column >= SIZE || row >= SIZE) {
            throw new IndexOutOfBoundsException("Cell " + column + ", " + row + " is outside the drawing");
        }
        return row * SIZE + column;
    }

    public boolean isSet(int column, int row) {
        return cells.get(index(column, row));
    }

    public boolean isEmpty() {
        return cells.isEmpty();
    }

    public int cellCount() {
        return cells.cardinality();
    }

    /** This grid with one cell changed; this grid itself when the cell already has that state. */
    public DrawingGrid withCell(int column, int row, boolean set) {
        int index = index(column, row);
        if (cells.get(index) == set) {
            return this;
        }
        BitSet changed = (BitSet) cells.clone();
        changed.set(index, set);
        return new DrawingGrid(changed);
    }

    public String toHex() {
        StringBuilder hex = new StringBuilder(HEX_LENGTH);
        for (int digit = 0; digit < HEX_LENGTH; digit++) {
            int value = 0;
            for (int bit = 0; bit < 4; bit++) {
                if (cells.get(digit * 4 + bit)) {
                    value |= 8 >> bit;
                }
            }
            hex.append(Character.forDigit(value, 16));
        }
        return hex.toString();
    }

    /** Throws {@link IllegalArgumentException} for anything but 57 hex digits naming cells inside the grid. */
    public static DrawingGrid fromHex(String hex) {
        if (hex.length() != HEX_LENGTH) {
            throw new IllegalArgumentException("Expected " + HEX_LENGTH + " hex digits, got " + hex.length());
        }
        BitSet cells = new BitSet(CELLS);
        for (int digit = 0; digit < HEX_LENGTH; digit++) {
            int value = Character.digit(hex.charAt(digit), 16);
            if (value < 0) {
                throw new IllegalArgumentException("Not a hex digit: " + hex.charAt(digit));
            }
            for (int bit = 0; bit < 4; bit++) {
                if ((value & 8 >> bit) != 0) {
                    if (digit * 4 + bit >= CELLS) {
                        throw new IllegalArgumentException("The last digit sets cells outside the drawing");
                    }
                    cells.set(digit * 4 + bit);
                }
            }
        }
        return new DrawingGrid(cells);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof DrawingGrid && cells.equals(((DrawingGrid) other).cells);
    }

    @Override
    public int hashCode() {
        return cells.hashCode();
    }
}
