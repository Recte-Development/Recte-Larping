package cc.recte.gui.menu;

import cc.recte.gui.menu.MenuLayout.Box;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MenuLayoutTest {
    @ParameterizedTest(name = "height {0}: rows {1}, logo {2}, brand scale {3}")
    @CsvSource({
            "200, 18, 16, 1.0",
            "219, 18, 16, 1.0",
            "220, 20, 22, 1.25",
            "239, 20, 22, 1.25",
            "240, 22, 22, 1.25",
            "299, 22, 22, 1.25",
            "300, 28, 30, 1.75",
            "359, 28, 30, 1.75",
            "360, 28, 38, 1.75",
            "540, 28, 38, 1.75",
    })
    void sizesStepDownOnShortScreens(int height, int rowHeight, int logoSize, float brandScale) {
        MenuLayout layout = MenuLayout.calculate(427, height, 40, 2, 2);

        assertEquals(rowHeight, layout.rowHeight);
        assertEquals(logoSize, layout.logoSize);
        assertEquals(brandScale, layout.brandScale(), 0f);
    }

    @Test
    void matchesTheReferenceWithItsThreePlusTwoRows() {
        MenuLayout layout = MenuLayout.calculate(427, 240, 57, 3, 2);

        assertEquals(68, layout.menuY);
        assertEquals(109, layout.primary(0).x);
        assertEquals(120, layout.primary(2).y);
        assertEquals(150, layout.secondary(0).y);
        assertEquals(176, layout.secondary(1).y);
        Box quit = layout.quit(2);
        assertEquals(206, quit.y);
        assertEquals(163, quit.x);
        assertEquals(100, quit.width);
        assertEquals(18, quit.height);
    }

    @Test
    void secondaryRowsFollowTheirCount() {
        MenuLayout layout = MenuLayout.calculate(427, 240, 40, 2, 3);

        assertEquals(68, layout.menuY);
        assertEquals(94, layout.primary(1).y);
        assertEquals(124, layout.secondary(0).y);
        assertEquals(176, layout.secondary(2).y);
        assertEquals(206, layout.quit(3).y);
    }

    @Test
    void theLockupIsCenteredOverTheColumn() {
        MenuLayout layout = MenuLayout.calculate(960, 540, 40, 2, 2);
        Box logo = layout.logo();
        Box title = layout.title();

        assertEquals(421, logo.x);
        assertEquals(154, logo.y);
        assertEquals(38, logo.width);
        assertEquals(469, title.x);
        assertEquals(70, title.width);
        assertEquals(16, title.height);
        assertEquals(165, title.y);
        assertEquals(960 - (title.x + title.width), logo.x);
    }

    @ParameterizedTest(name = "{0}x{1}")
    @CsvSource({
            "320, 240", "427, 240", "480, 270", "640, 360", "854, 480", "960, 540", "1920, 1080",
    })
    void everyRowStaysOnScreen(int width, int height) {
        for (int secondaryRows = 2; secondaryRows <= 3; secondaryRows++) {
            MenuLayout layout = MenuLayout.calculate(width, height, 40, 2, secondaryRows);
            Box quit = layout.quit(secondaryRows);
            assertTrue(layout.logo().y >= 0, "logo above the screen");
            assertTrue(quit.y + quit.height <= height, "quit row below the screen");
            assertTrue(layout.primary(0).x >= 0 && layout.primary(0).x + layout.menuWidth <= width);
        }
    }
}
