package cc.recte.module.impl.overlay;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CrosshairMaskTest {
    private static final int WHITE = 0xFFFFFFFF;

    @Test
    void anUprightCrossFillsWholeScreenPixels() {
        CrosshairMask mask = new CrosshairMask(CrosshairStyle.CROSS, 7, 1, false, 2);
        RecordingRenderer renderer = new RecordingRenderer();

        mask.draw(renderer, 100, 60, 0, WHITE);

        // Arms 2 pixels thick, 4 to 14 pixels out from the center at the pixel corner (200, 120).
        Set<Long> arms = new HashSet<Long>();
        for (int out = 4; out < 14; out++) {
            for (int across = -1; across < 1; across++) {
                arms.add(pixel(200 + out, 120 + across));
                arms.add(pixel(199 - out, 120 + across));
                arms.add(pixel(200 + across, 120 + out));
                arms.add(pixel(200 + across, 119 - out));
            }
        }
        Map<Long, Integer> fill = coverage(renderer, 0xFFFFFF);
        assertEquals(arms, fill.keySet());
        assertEquals(Collections.singleton(255), new HashSet<Integer>(fill.values()));
        for (RecordingRenderer.Call call : renderer.calls("rect")) {
            assertEquals(0.5f, call.scale);
        }
    }

    @Test
    void anOddLineWidthCentersTheCrossOnAPixel() {
        // At GUI scale 3 a 1-unit line is 3 pixels wide, so the cross centers on the pixel at (300, 180).
        CrosshairMask mask = new CrosshairMask(CrosshairStyle.CROSS, 7, 1, false, 3);
        RecordingRenderer renderer = new RecordingRenderer();

        mask.draw(renderer, 100, 60, 0, WHITE);

        Set<Integer> rightArmRows = new TreeSet<Integer>();
        Set<Integer> topArmColumns = new TreeSet<Integer>();
        for (Map.Entry<Long, Integer> pixel : coverage(renderer, 0xFFFFFF).entrySet()) {
            assertEquals(255, (int) pixel.getValue());
            if (x(pixel.getKey()) > 303) {
                rightArmRows.add(y(pixel.getKey()));
            }
            if (y(pixel.getKey()) < 177) {
                topArmColumns.add(x(pixel.getKey()));
            }
        }
        assertEquals(new TreeSet<Integer>(Arrays.asList(179, 180, 181)), rightArmRows);
        assertEquals(new TreeSet<Integer>(Arrays.asList(299, 300, 301)), topArmColumns);
    }

    @ParameterizedTest
    @EnumSource(CrosshairStyle.class)
    void turningKeepsTheWholeShapeAndOutlineInsideTheMask(CrosshairStyle style) {
        // The largest shape with the widest line and an outline, at 45 degrees, where corners reach farthest.
        CrosshairMask mask = new CrosshairMask(style, 24, 5, true, 4);

        long upright = paintedAlpha(mask, 0);
        long turned = paintedAlpha(mask, Math.PI / 4);

        assertTrue(upright > 0);
        assertEquals(upright, turned, upright * 0.02);
    }

    @Test
    void theOutlineIsADarkRingAroundTheFillDrawnFirst() {
        CrosshairMask mask = new CrosshairMask(CrosshairStyle.DOT, 9, 1, true, 2);
        RecordingRenderer renderer = new RecordingRenderer();

        mask.draw(renderer, 50, 50, 0, WHITE);

        Map<Long, Integer> fill = coverage(renderer, 0xFFFFFF);
        Map<Long, Integer> outline = coverage(renderer, 0x000000);
        assertFalse(outline.isEmpty());
        for (long pixel : outline.keySet()) {
            Integer under = fill.get(pixel);
            assertTrue(under == null || under < 255);
            // The dot is 6 pixels in radius around the screen point (100, 100); the outline adds 1 pixel.
            double distance = Math.hypot(x(pixel) + 0.5 - 100, y(pixel) + 0.5 - 100);
            assertTrue(distance > 5 && distance < 8, "outline pixel at distance " + distance);
        }
        assertEquals(0, renderer.calls("rect").get(0).argb & 0xFFFFFF);
    }

    @Test
    void everyRunCarriesTheColorAndItsAlpha() {
        CrosshairMask mask = new CrosshairMask(CrosshairStyle.STAR, 7, 1, false, 2);
        RecordingRenderer renderer = new RecordingRenderer();

        mask.draw(renderer, 50, 50, 0.3, 0x80FF0000);

        int strongest = 0;
        for (RecordingRenderer.Call call : renderer.calls("rect")) {
            assertEquals(0xFF0000, call.argb & 0xFFFFFF);
            strongest = Math.max(strongest, call.argb >>> 24);
        }
        assertEquals(0x80, strongest);
    }

    @Test
    void aTransparentColorDrawsNothing() {
        CrosshairMask mask = new CrosshairMask(CrosshairStyle.HEART, 7, 1, true, 2);
        RecordingRenderer renderer = new RecordingRenderer();

        mask.draw(renderer, 50, 50, 0, 0x00FFFFFF);

        assertTrue(renderer.calls.isEmpty());
    }

    @Test
    void aboveGuiScaleFourEachMaskPixelIsABlockOfScreenPixels() {
        CrosshairMask mask = new CrosshairMask(CrosshairStyle.CROWN, 7, 1, false, 8);
        RecordingRenderer renderer = new RecordingRenderer();

        mask.draw(renderer, 100, 60, 0.4, WHITE);

        assertFalse(renderer.calls("rect").isEmpty());
        for (RecordingRenderer.Call call : renderer.calls("rect")) {
            assertEquals(0, call.x % 2);
            assertEquals(0, call.y % 2);
            assertEquals(0, call.width % 2);
            assertEquals(2, call.height);
        }
    }

    @Test
    void aMaskMatchesOnlyTheSettingsItWasBuiltFor() {
        CrosshairMask mask = new CrosshairMask(CrosshairStyle.CROSS, 7, 1, false, 2);

        assertTrue(mask.matches(CrosshairStyle.CROSS, 7, 1, false, 2));
        assertFalse(mask.matches(CrosshairStyle.DOT, 7, 1, false, 2));
        assertFalse(mask.matches(CrosshairStyle.CROSS, 8, 1, false, 2));
        assertFalse(mask.matches(CrosshairStyle.CROSS, 7, 2, false, 2));
        assertFalse(mask.matches(CrosshairStyle.CROSS, 7, 1, true, 2));
        assertFalse(mask.matches(CrosshairStyle.CROSS, 7, 1, false, 3));
    }

    /** Alpha by screen pixel, of the runs drawn in the given color; fails if a pixel is drawn twice. */
    private static Map<Long, Integer> coverage(RecordingRenderer renderer, int rgb) {
        Map<Long, Integer> pixels = new HashMap<Long, Integer>();
        for (RecordingRenderer.Call call : renderer.calls("rect")) {
            if ((call.argb & 0xFFFFFF) != rgb) {
                continue;
            }
            for (int x = (int) call.x; x < call.x + call.width; x++) {
                for (int y = (int) call.y; y < call.y + call.height; y++) {
                    assertNull(pixels.put(pixel(x, y), call.argb >>> 24));
                }
            }
        }
        return pixels;
    }

    private static long paintedAlpha(CrosshairMask mask, double angle) {
        RecordingRenderer renderer = new RecordingRenderer();
        mask.draw(renderer, 200, 150, angle, WHITE);
        long total = 0;
        for (RecordingRenderer.Call call : renderer.calls("rect")) {
            total += (long) (call.argb >>> 24) * (long) (call.width * call.height);
        }
        return total;
    }

    private static long pixel(int x, int y) {
        return (long) x << 32 | (y & 0xFFFFFFFFL);
    }

    private static int x(long pixel) {
        return (int) (pixel >> 32);
    }

    private static int y(long pixel) {
        return (int) pixel;
    }
}
