package cc.recte.module.impl.overlay;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.Arrays;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CrosshairShapeTest {
    @Test
    void anUprightCrossFillsWholeScreenPixels() {
        CrosshairShape.Raster raster = render(CrosshairStyle.CROSS, 7, 1, false, 2);

        // Arms 2 pixels thick, 4 to 14 pixels out from the center between pixels 16 and 17.
        assertEquals(34, raster.width);
        for (int y = 0; y < raster.height; y++) {
            for (int x = 0; x < raster.width; x++) {
                int dx = x < 17 ? 16 - x : x - 17;
                int dy = y < 17 ? 16 - y : y - 17;
                boolean arm = dx >= 4 && dx < 14 && dy < 1 || dy >= 4 && dy < 14 && dx < 1;
                assertEquals(arm ? 255 : 0, fill(raster, x, y), "pixel " + x + ", " + y);
            }
        }
    }

    @Test
    void anOddLineWidthCentersTheCrossOnAPixel() {
        // At 3 pixels per GUI pixel a 1-unit line is 3 pixels wide, centered on pixel 25 of 51.
        CrosshairShape.Raster raster = render(CrosshairStyle.CROSS, 7, 1, false, 3);

        assertEquals(51, raster.width);
        TreeSet<Integer> rightArmRows = new TreeSet<Integer>();
        for (int y = 0; y < raster.height; y++) {
            if (fill(raster, 40, y) > 0) {
                assertEquals(255, fill(raster, 40, y));
                rightArmRows.add(y);
            }
        }
        assertEquals(new TreeSet<Integer>(Arrays.asList(24, 25, 26)), rightArmRows);
    }

    @Test
    void theOutlineLayerIsARingAroundTheFill() {
        CrosshairShape.Raster raster = render(CrosshairStyle.DOT, 9, 1, true, 2);

        int ringPixels = 0;
        for (int y = 0; y < raster.height; y++) {
            for (int x = 0; x < raster.width; x++) {
                int fill = fill(raster, x, y);
                int ring = outline(raster, x, y);
                assertTrue(fill + ring <= 255);
                if (ring > 0) {
                    ringPixels++;
                    // The dot has a 6-pixel radius around the raster's center; the outline adds one pixel.
                    double distance = Math.hypot(x + 0.5 - raster.width / 2.0, y + 0.5 - raster.height / 2.0);
                    assertTrue(distance > 5 && distance < 8, "ring pixel at distance " + distance);
                }
            }
        }
        assertTrue(ringPixels > 0);
    }

    @ParameterizedTest
    @EnumSource(value = CrosshairStyle.class, names = "IMAGE", mode = EnumSource.Mode.EXCLUDE)
    void everyStyleLeavesTheRastersBorderClearForTurning(CrosshairStyle style) {
        CrosshairShape.Raster raster = render(style, 24, 5, true, 4);

        int covered = 0;
        for (int y = 0; y < raster.height; y++) {
            for (int x = 0; x < raster.width; x++) {
                boolean border = x < 2 || y < 2 || x >= raster.width - 2 || y >= raster.height - 2;
                if (border) {
                    assertEquals(0, fill(raster, x, y) + outline(raster, x, y), style + " at " + x + ", " + y);
                } else if (fill(raster, x, y) > 0) {
                    covered++;
                }
            }
        }
        assertTrue(covered > 0, style + " drew nothing");
    }

    @Test
    void theDrawingFillsItsSetCells() {
        // Size 7 makes a cell one GUI pixel, two screen pixels at scale 2: the center cell covers pixels 16 and 17.
        CrosshairShape.Raster raster = render(CrosshairStyle.DRAW_YOUR_OWN, 7, 1, false, 2);

        assertEquals(255, fill(raster, 16, 16));
        assertEquals(255, fill(raster, 17, 17));
        assertEquals(0, fill(raster, 18, 16), "the default drawing leaves the cells next to the center clear");
        assertEquals(255, fill(raster, 20, 16), "cell 9 of the center row is set");
    }

    @Test
    void extentsMatchTheReferenceRoom() {
        assertEquals(9, CrosshairShape.extent(CrosshairStyle.CROSS, 7, 1, false));
        assertEquals(10, CrosshairShape.extent(CrosshairStyle.CROSS, 7, 1, true));
        assertEquals(12, CrosshairShape.extent(CrosshairStyle.DRAW_YOUR_OWN, 7, 1, false));
        assertEquals(29, CrosshairShape.extent(CrosshairStyle.STAR_OF_DAVID, 24, 5, true));
    }

    @Test
    void scalesRoundToEighthsBetweenHalfAndEight() {
        assertEquals(2.0, CrosshairShape.clampScale(2.06));
        assertEquals(1.375, CrosshairShape.clampScale(1.38));
        assertEquals(0.5, CrosshairShape.clampScale(0.1));
        assertEquals(8.0, CrosshairShape.clampScale(12));
    }

    @Test
    void theImageStyleHasNoOutline() {
        assertThrows(IllegalArgumentException.class,
                () -> new CrosshairShape.Geometry(CrosshairStyle.IMAGE, 7, 1, false, 2, null));
    }

    private static CrosshairShape.Raster render(CrosshairStyle style, int size, int thickness, boolean outline,
                                                double scale) {
        return new CrosshairShape(new CrosshairShape.Geometry(style, size, thickness, outline, scale,
                DrawingGrid.DEFAULT_CROSSHAIR)).render();
    }

    private static int fill(CrosshairShape.Raster raster, int x, int y) {
        return raster.pixels[y * raster.width + x] >>> 24;
    }

    private static int outline(CrosshairShape.Raster raster, int x, int y) {
        return raster.pixels[raster.width * raster.height + y * raster.width + x] >>> 24;
    }
}
