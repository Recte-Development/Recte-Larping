package cc.recte.module.impl.misc;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CornerMaskTest {
    @Test
    void aDiscIsEmptyAtTheOuterCornerAndSolidNearItsCenter() {
        CornerMask mask = CornerMask.disc(8);

        assertEquals(8, mask.size());
        assertEquals(0x00FFFFFF, pixel(mask, 0, 0));
        assertEquals(0xFFFFFFFF, pixel(mask, 7, 7));
        assertEquals(0xFFFFFFFF, pixel(mask, 7, 0));
        assertEquals(0xFFFFFFFF, pixel(mask, 0, 7));
    }

    @Test
    void edgePixelsArePartlyCovered() {
        // The circle crosses the diagonal at about 2.3 pixels from the outer corner.
        int edge = CornerMask.disc(8).argb()[2 * 8 + 2] >>> 24;

        assertTrue(edge > 0 && edge < 255, "alpha " + edge);
    }

    @Test
    void aRingIsHollow() {
        CornerMask ring = CornerMask.ring(8, 1);

        assertEquals(0x00FFFFFF, pixel(ring, 7, 7));
        assertEquals(0xFFFFFFFF, pixel(ring, 7, 0));
        assertEquals(0x00FFFFFF, pixel(ring, 7, 2));
    }

    @Test
    void masksAreSharedPerShape() {
        assertSame(CornerMask.disc(5), CornerMask.disc(5));
        assertSame(CornerMask.disc(5), CornerMask.ring(5, 5));
        assertNotSame(CornerMask.disc(5), CornerMask.ring(5, 1));
    }

    private static int pixel(CornerMask mask, int x, int y) {
        return mask.argb()[y * mask.size() + x];
    }
}
