package cc.recte.module.impl.world;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class SelectionGlideTest {
    private static final double[] BLOCK = {0, 64, 0, 1, 65, 1};
    private static final double[] NEXT_BLOCK = {1, 64, 0, 2, 65, 1};
    private static final double[] FAR_BLOCK = {20, 64, 0, 21, 65, 1};

    @Test
    void showsNothingBeforeTheFirstTarget() {
        SelectionGlide glide = new SelectionGlide();

        assertNull(glide.update(null, 0, 0.24));
        assertEquals(0, glide.alpha());
    }

    @Test
    void firstTargetAppearsInPlaceAndFadesIn() {
        SelectionGlide glide = new SelectionGlide();

        assertArrayEquals(BLOCK, glide.update(BLOCK, 0, 0.24), 1e-9);
        assertEquals(0, glide.alpha(), 1e-9);
        assertArrayEquals(BLOCK, glide.update(BLOCK, 0.05, 0.24), 1e-9);
        assertEquals(0.875, glide.alpha(), 1e-9);
        glide.update(BLOCK, 0.1, 0.24);
        assertEquals(1, glide.alpha(), 1e-9);
    }

    @Test
    void nearbyTargetGlidesFromTheShownBoxWithEaseOut() {
        SelectionGlide glide = new SelectionGlide();
        glide.update(BLOCK, 0, 0.24);
        glide.update(BLOCK, 1, 0.24);

        assertArrayEquals(BLOCK, glide.update(NEXT_BLOCK, 1, 0.24), 1e-9);
        // Half the time covers 1 - 0.5^3 of the way.
        assertEquals(0.875, glide.update(NEXT_BLOCK, 1.12, 0.24)[0], 1e-9);
        assertEquals(1, glide.alpha(), 1e-9);
        assertArrayEquals(NEXT_BLOCK, glide.update(NEXT_BLOCK, 1.24, 0.24), 1e-9);
    }

    @Test
    void retargetingMidGlideStartsFromWhereTheBoxIs() {
        SelectionGlide glide = new SelectionGlide();
        glide.update(BLOCK, 0, 0.24);
        glide.update(BLOCK, 1, 0.24);
        glide.update(NEXT_BLOCK, 1, 0.24);
        double x = glide.update(NEXT_BLOCK, 1.12, 0.24)[0];

        assertEquals(x, glide.update(BLOCK, 1.12, 0.24)[0], 1e-9);
        assertArrayEquals(BLOCK, glide.update(BLOCK, 1.36, 0.24), 1e-9);
    }

    @Test
    void distantTargetIsJumpedToAndFadedIn() {
        SelectionGlide glide = new SelectionGlide();
        glide.update(BLOCK, 0, 0.24);
        glide.update(BLOCK, 1, 0.24);

        assertArrayEquals(FAR_BLOCK, glide.update(FAR_BLOCK, 1, 0.24), 1e-9);
        assertEquals(0, glide.alpha(), 1e-9);
    }

    @Test
    void lostTargetFadesOutWhereItWas() {
        SelectionGlide glide = new SelectionGlide();
        glide.update(BLOCK, 0, 0.24);
        glide.update(BLOCK, 1, 0.24);

        assertArrayEquals(BLOCK, glide.update(null, 1, 0.24), 1e-9);
        assertEquals(1, glide.alpha(), 1e-9);
        assertArrayEquals(BLOCK, glide.update(null, 1.1, 0.24), 1e-9);
        assertEquals(0, glide.alpha(), 1e-9);
    }

    @Test
    void targetAfterAFadeOutAppearsInPlace() {
        SelectionGlide glide = new SelectionGlide();
        glide.update(BLOCK, 0, 0.24);
        glide.update(null, 1, 0.24);
        glide.update(null, 2, 0.24);

        assertArrayEquals(NEXT_BLOCK, glide.update(NEXT_BLOCK, 2, 0.24), 1e-9);
        assertEquals(0, glide.alpha(), 1e-9);
    }

    @Test
    void zeroTransitionMovesInstantly() {
        SelectionGlide glide = new SelectionGlide();
        glide.update(BLOCK, 0, 0);
        glide.update(BLOCK, 1, 0);

        assertArrayEquals(NEXT_BLOCK, glide.update(NEXT_BLOCK, 1, 0), 1e-9);
    }

    @Test
    void resetForgetsTheShownBox() {
        SelectionGlide glide = new SelectionGlide();
        glide.update(BLOCK, 0, 0.24);
        glide.update(BLOCK, 1, 0.24);
        glide.reset();

        assertNull(glide.update(null, 1, 0.24));
        assertEquals(0, glide.alpha());
    }
}
