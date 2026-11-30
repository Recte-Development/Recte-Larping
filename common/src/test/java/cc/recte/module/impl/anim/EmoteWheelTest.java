package cc.recte.module.impl.anim;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EmoteWheelTest {
    @Test
    void placesRunClockwiseFromTheTopOutsideTheDeadZone() {
        assertEquals(0, EmoteWheel.placeAt(0, -100, 54));
        assertEquals(1, EmoteWheel.placeAt(70, -70, 54));
        assertEquals(2, EmoteWheel.placeAt(100, 0, 54));
        assertEquals(4, EmoteWheel.placeAt(0, 100, 54));
        assertEquals(6, EmoteWheel.placeAt(-100, 0, 54));
        assertEquals(7, EmoteWheel.placeAt(-70, -70, 54));
        assertEquals(0, EmoteWheel.placeAt(-30, -100, 54));
        assertEquals(-1, EmoteWheel.placeAt(30, -30, 54));
    }

    @Test
    void wedgeMasksCoverTheSectorWithAThinRimAndAnOuterBand() {
        int density = 2;
        int width = WheelWedge.WIDTH * density;
        int layer = width * WheelWedge.HEIGHT * density;
        int[] pixels = WheelWedge.pixels(density);

        int middle = pixel(width, density, 0f, -98f);
        int outerEdge = pixel(width, density, 0f, -140.5f);
        int corner = pixel(width, density, -WheelWedge.WIDTH / 2f + 0.5f, WheelWedge.TOP + 0.5f);
        assertEquals(255, pixels[middle] >>> 24);
        assertEquals(0, pixels[layer + middle] >>> 24);
        assertEquals(0, pixels[2 * layer + middle] >>> 24);
        assertEquals(255, pixels[2 * layer + outerEdge] >>> 24);
        assertEquals(0, pixels[corner] >>> 24);
        assertEquals(98 * Math.sin(Math.PI / 8) - 2, WheelWedge.distanceInside(0, -98), 1e-9);
    }

    /** Index of the texture pixel under a point in wheel pixels. */
    private static int pixel(int width, int density, float x, float y) {
        int column = (int) ((x - WheelWedge.LEFT) * density);
        int row = (int) ((y - WheelWedge.TOP) * density);
        return row * width + column;
    }
}
