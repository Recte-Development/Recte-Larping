package cc.recte.gui.click;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClickGuiLayoutTest {
    @ParameterizedTest(name = "{0}x{1} window: {2} pixels per unit")
    @CsvSource({
            "1920, 1080, 1.6",
            "1280, 720, 1.6",
            "854, 480, 1.6",
            "1100, 700, 1.6",
            "639, 480, 0.8",
            "800, 479, 0.8",
    })
    void unitsAreEightyPercentOfGuiScaleTwo(float width, float height, float unitPixels) {
        assertEquals(unitPixels, ClickGuiScreen.unitPixels(width, height, 1f), 1e-6f);
    }

    @Test
    void windowsJustShortOfTheWideLayoutGetExactlyItsWidth() {
        assertEquals(1200f / ClickGuiLayout.WIDE_MIN_WIDTH, ClickGuiScreen.unitPixels(1200, 700, 1f), 1e-6f);
        assertEquals(1.5f, ClickGuiScreen.unitPixels(1149, 700, 1f), 1e-6f);
        assertEquals(1.6f, ClickGuiScreen.unitPixels(1148, 700, 1f), 1e-6f);
    }

    @Test
    void theClickUiScaleGrowsUnitsUntilTheScreenIs640By360Units() {
        assertEquals(0.8f, ClickGuiScreen.unitPixels(1920, 1080, 0.5f), 1e-6f);
        assertEquals(2.4f, ClickGuiScreen.unitPixels(1920, 1080, 1.5f), 1e-6f);
        assertEquals(3f, ClickGuiScreen.unitPixels(1920, 1080, 2f), 1e-6f);
        assertEquals(1.6f, ClickGuiScreen.unitPixels(1000, 560, 2f), 1e-6f);
    }

    @Test
    void smallScreensPutTheInspectorInsideTheWindow() {
        ClickGuiLayout layout = ClickGuiLayout.calculate(534, 300, 1.0);

        assertFalse(layout.wide);
        assertEquals(8, layout.sidebarX());
        assertEquals(142, layout.left);
        assertEquals(384, layout.width);
        assertEquals(8, layout.top);
        assertEquals(284, layout.height);
        assertEquals(58, layout.bodyTop);
        assertEquals(248, layout.bottom);
        assertEquals(layout.contentX, layout.inspectorX);
        assertEquals(layout.right, layout.inspectorRight());
    }

    @Test
    void wideScreensSlideTheWindowAsideForTheInspector() {
        ClickGuiLayout closed = ClickGuiLayout.calculate(1200, 675, 0.0);
        ClickGuiLayout quarter = ClickGuiLayout.calculate(1200, 675, 0.25);
        ClickGuiLayout open = ClickGuiLayout.calculate(1200, 675, 0.5);

        assertTrue(closed.wide);
        assertEquals(384, closed.left);
        assertEquals(566, closed.width);
        assertEquals(133, closed.top);
        assertEquals(408, closed.height);
        assertEquals(325, quarter.left);
        assertEquals(266, open.left);
        assertEquals(844, open.inspectorX);
        assertEquals(1068, open.inspectorRight());
        assertEquals(open.inspectorX, closed.inspectorX);
        assertTrue(open.inspectorRight() <= 1200 - 8);
    }

    @Test
    void theInspectorPanelNeedsTheWideWidth() {
        assertTrue(ClickGuiLayout.calculate(ClickGuiLayout.WIDE_MIN_WIDTH, 500, 0.0).wide);
        assertFalse(ClickGuiLayout.calculate(ClickGuiLayout.WIDE_MIN_WIDTH - 1, 500, 0.0).wide);
    }

    @ParameterizedTest(name = "{0} units wide: {1} columns of {2}")
    @CsvSource({
            "400, 1, 218",
            "534, 2, 172",
            "1200, 2, 263",
    })
    void cardsTakeTwoColumnsWhenThereIsRoom(int screenWidth, int columns, int cardWidth) {
        ClickGuiLayout layout = ClickGuiLayout.calculate(screenWidth, 300, 0.0);

        assertEquals(columns, layout.columns());
        assertEquals(cardWidth, layout.cardWidth());
    }

    @Test
    void gridHeightCountsStartedRows() {
        ClickGuiLayout twoColumns = ClickGuiLayout.calculate(1200, 675, 0.0);

        assertEquals(0, twoColumns.gridHeight(0));
        assertEquals(ClickGuiLayout.CARD_PITCH, twoColumns.gridHeight(1));
        assertEquals(3 * ClickGuiLayout.CARD_PITCH, twoColumns.gridHeight(5));
    }

    @ParameterizedTest(name = "{0} items on a {1}-unit screen: pitch {2}")
    @CsvSource({
            "0, 300, 28",
            "2, 300, 28",
            "8, 300, 22",
            "6, 300, 28",
            "7, 300, 24",
    })
    void sidebarItemsShareTheNavigationHeight(int items, int screenHeight, int pitch) {
        assertEquals(pitch, ClickGuiLayout.calculate(534, screenHeight, 0.0).navigationPitch(items));
    }
}
