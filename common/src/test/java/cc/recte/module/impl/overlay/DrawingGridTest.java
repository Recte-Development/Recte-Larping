package cc.recte.module.impl.overlay;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DrawingGridTest {
    @Test
    void theDefaultIsACenterDotWithFourArmsTwoCellsOut() {
        DrawingGrid drawing = DrawingGrid.DEFAULT_CROSSHAIR;

        assertEquals(13, drawing.cellCount());
        assertTrue(drawing.isSet(7, 7));
        assertFalse(drawing.isSet(8, 7));
        assertTrue(drawing.isSet(9, 7));
        assertTrue(drawing.isSet(11, 7));
        assertFalse(drawing.isSet(12, 7));
        assertTrue(drawing.isSet(7, 3));
    }

    @Test
    void cellsAreFourToAHexDigitInRowOrderFirstCellHighest() {
        DrawingGrid corners = DrawingGrid.EMPTY.withCell(0, 0, true).withCell(3, 0, true).withCell(14, 14, true);

        String hex = corners.toHex();

        assertEquals(57, hex.length());
        assertEquals('9', hex.charAt(0));
        // Cell 224, the last one, is the highest bit of the 57th digit.
        assertEquals('8', hex.charAt(56));
        assertEquals(corners, DrawingGrid.fromHex(hex));
        assertEquals(DrawingGrid.DEFAULT_CROSSHAIR, DrawingGrid.fromHex(DrawingGrid.DEFAULT_CROSSHAIR.toHex()));
    }

    @Test
    void changingACellToItsCurrentStateKeepsTheSameGrid() {
        DrawingGrid drawing = DrawingGrid.DEFAULT_CROSSHAIR;

        assertSame(drawing, drawing.withCell(7, 7, true));
        assertFalse(drawing.withCell(7, 7, false).isSet(7, 7));
        assertTrue(drawing.isSet(7, 7));
    }

    @Test
    void rejectsAnythingButFiftySevenDigitsInsideTheGrid() {
        String zeros = DrawingGrid.EMPTY.toHex();

        assertThrows(IllegalArgumentException.class, () -> DrawingGrid.fromHex(""));
        assertThrows(IllegalArgumentException.class, () -> DrawingGrid.fromHex(zeros + "0"));
        assertThrows(IllegalArgumentException.class, () -> DrawingGrid.fromHex("g" + zeros.substring(1)));
        // The 57th digit holds only cell 224; its lower bits would be cells 225 to 227.
        assertThrows(IllegalArgumentException.class, () -> DrawingGrid.fromHex(zeros.substring(1) + "1"));
        assertEquals(DrawingGrid.EMPTY.withCell(14, 14, true), DrawingGrid.fromHex(zeros.substring(1) + "8"));
    }

    @Test
    void cellsOutsideTheGridAreRejected() {
        assertThrows(IndexOutOfBoundsException.class, () -> DrawingGrid.EMPTY.withCell(15, 0, true));
        assertThrows(IndexOutOfBoundsException.class, () -> DrawingGrid.EMPTY.isSet(0, -1));
    }
}
