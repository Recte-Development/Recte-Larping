package cc.recte.module.impl.cosmetic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WingMotionTest {
    @Test
    void theTrailingEdgeIsFilledWithTheReferenceCurve() {
        // Rows 5, 6, 8, 9, 11, 12, 14 and 15 of the reference's computed rest table.
        float[][] expected = {
                {1.19787f, 0.08240f, 0.06733f}, {1.08453f, -0.10760f, 0.06067f},
                {0.93333f, -0.31089f, 0.05000f}, {0.76667f, -0.34422f, 0.04000f},
                {0.50267f, -0.40533f, 0.02656f}, {0.30933f, -0.45533f, 0.01822f},
                {0.10489f, -0.39378f, 0.00711f}, {0.07156f, -0.16044f, 0.00544f}};
        int[] rows = {5, 6, 8, 9, 11, 12, 14, 15};
        for (int i = 0; i < rows.length; i++) {
            for (int axis = 0; axis < 3; axis++) {
                assertEquals(expected[i][axis], LuminousWings.REST[rows[i] * 3 + axis], 1e-5f, "row " + rows[i]);
            }
        }
    }

    @Test
    void theFirstUpdateSnapsAndLaterOnesEase() {
        WingMotion motion = new WingMotion();
        motion.update(100, true, 2, false, 0, false, 0, 64, 0, 0, 0, false);
        assertEquals(1, motion.crouch);
        assertEquals(1, motion.walk);

        // One tick later: crouch eases with a 0.13 s time constant, walking with 0.19 s.
        motion.update(101, false, 0, false, 0, false, 0, 64, 0, 0, 0, false);
        assertEquals((float) Math.exp(-0.05 / 0.13), motion.crouch, 1e-5f);
        assertEquals((float) Math.exp(-0.05 / 0.19), motion.walk, 1e-5f);
    }

    @Test
    void aTeleportOrALongGapResetsTheState() {
        WingMotion motion = new WingMotion();
        motion.update(100, true, 0, false, 0, false, 0, 64, 0, 0, 0, false);
        motion.update(101, false, 0, false, 0, false, 9, 64, 0, 0, 0, false);
        assertEquals(0, motion.crouch);

        motion.update(102, true, 0, false, 0, false, 9, 64, 0, 0, 0, false);
        motion.update(113, false, 0, false, 0, false, 9, 64, 0, 0, 0, false);
        assertEquals(0, motion.crouch);
    }

    @Test
    void fireworksDrivePowerStrokesWhileGliding() {
        WingMotion motion = new WingMotion();
        motion.update(100, false, 0, true, 40, false, 0, 64, 0, 0, 1, false);
        for (int tick = 1; tick <= 5; tick++) {
            motion.update(100 + tick, false, 0, true, 40 + tick, false, 0, 64, tick, 0, 1, true);
        }
        assertTrue(motion.boost > 0.9f, "boost " + motion.boost);
        assertEquals(5 * (float) (Math.PI * 2 / 11), motion.boostPhase, 1e-4f);
    }

    @Test
    void aSteepDescentWhileGlidingIsADive() {
        WingMotion motion = new WingMotion();
        motion.update(100, false, 0, true, 40, false, 0, 64, 0, -1, 1, false);
        assertEquals(1, motion.dive);

        motion.update(100.5f, false, 0, true, 40.5f, false, 0, 64, 0, 0, 1, false);
        assertTrue(motion.dive < 1 && motion.dive > 0.5f, "dive " + motion.dive);
    }
}
