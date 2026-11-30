package cc.recte.module.impl.misc;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CameraSmootherTest {
    private static final double FRAME = 1 / 60.0;

    @Test
    void theFirstTargetPlacesThePivot() {
        CameraSmoother smoother = new CameraSmoother();
        smoother.advance(3, 4, 5, FRAME, false, 0.9, 0.93, 2.2, 1.4);

        assertEquals(3, smoother.x());
        assertEquals(4, smoother.y());
        assertEquals(5, smoother.z());
    }

    @Test
    void theDefaultModeLeavesTheFactorOfTheDistanceEachSixtiethOfASecond() {
        CameraSmoother smoother = placedAtOrigin();
        smoother.advance(10, 10, 10, FRAME, false, 0.9, 0.5, 2.2, 1.4);

        assertEquals(1, smoother.x(), 1.0E-9);
        assertEquals(5, smoother.y(), 1.0E-9);
        assertEquals(1, smoother.z(), 1.0E-9);
    }

    @Test
    void longFramesCountAsAtMostAFiftiethOfASecond() {
        CameraSmoother smoother = placedAtOrigin();
        smoother.advance(10, 0, 0, 1, false, 0.9, 0.93, 2.2, 1.4);

        assertEquals(10 - 10 * Math.pow(0.9, 3), smoother.x(), 1.0E-9);
    }

    @Test
    void theSmoothModeStaysWithinABlockHorizontally() {
        CameraSmoother smoother = placedAtOrigin();
        smoother.advance(5, 0, 0, 0.05, true, 0.9, 0.93, 2.2, 1.4);
        assertEquals(4, smoother.x(), 1.0E-9);

        smoother.advance(5, 0, 0, 0.05, true, 0.9, 0.93, 2.2, 1.4);
        assertEquals(4.11, smoother.x(), 1.0E-9);
    }

    @Test
    void theSmoothModeSettlesVerticallyWithoutOvershooting() {
        CameraSmoother smoother = placedAtOrigin();
        double previous = 0;
        for (int i = 0; i < 200; i++) {
            smoother.advance(0, 2, 0, 0.05, true, 0.9, 0.93, 2.2, 1.4);
            assertTrue(smoother.y() >= previous && smoother.y() <= 2, "step " + i + ": " + smoother.y());
            previous = smoother.y();
        }
        assertEquals(2, smoother.y(), 1.0E-3);
    }

    @Test
    void farVerticalTargetsAreApproachedAtFourTimesTheVerticalSpeed() {
        CameraSmoother smoother = placedAtOrigin();
        smoother.advance(0, 20, 0, 0.05, true, 0.9, 0.93, 2.2, 1.4);

        assertEquals(0.28, smoother.y(), 1.0E-9);
    }

    @Test
    void clearingJumpsToTheNextTarget() {
        CameraSmoother smoother = placedAtOrigin();
        smoother.clear();
        smoother.advance(7, 8, 9, FRAME, true, 0.9, 0.93, 2.2, 1.4);

        assertEquals(7, smoother.x());
        assertEquals(8, smoother.y());
        assertEquals(9, smoother.z());
    }

    private static CameraSmoother placedAtOrigin() {
        CameraSmoother smoother = new CameraSmoother();
        smoother.advance(0, 0, 0, FRAME, false, 0.9, 0.93, 2.2, 1.4);
        return smoother;
    }
}
