package cc.recte.module.impl.overlay;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CrosshairRotationTest {
    private static final long SECOND = 1_000_000_000L;
    private static final long START = 50 * SECOND;
    private static final double QUARTER = Math.PI / 2;
    private static final double TURN_SECONDS = 0.35;

    @Test
    void spinAdvancesAtTheGivenSpeed() {
        CrosshairRotation rotation = new CrosshairRotation();
        rotation.spin(false, 180, START);

        assertEquals(Math.PI / 20, rotation.spin(true, 180, START + SECOND / 20), 1e-9);
        assertEquals(Math.PI / 10, rotation.spin(true, 180, START + SECOND / 10), 1e-9);
    }

    @Test
    void aLongFrameAdvancesTheSpinByATenthOfASecondAtMost() {
        CrosshairRotation rotation = new CrosshairRotation();
        rotation.spin(false, 360, START);
        rotation.spin(true, 360, START + SECOND / 20);

        double afterPause = rotation.spin(true, 360, START + 10 * SECOND);

        assertEquals(2 * Math.PI * 0.15, afterPause, 1e-9);
    }

    @Test
    void spinWrapsAtAFullTurnAndRestartsFromZeroWhenSwitchedOff() {
        CrosshairRotation rotation = new CrosshairRotation();
        rotation.spin(false, 360, START);
        double angle = 0;
        for (int step = 1; step <= 12; step++) {
            angle = rotation.spin(true, 360, START + step * SECOND / 10);
        }
        assertEquals(2 * Math.PI * 0.2, angle, 1e-9);

        assertEquals(0, rotation.spin(false, 360, START + 2 * SECOND));
        assertEquals(2 * Math.PI * 0.1, rotation.spin(true, 360, START + 2 * SECOND + SECOND / 10), 1e-9);
    }

    @Test
    void aClickTurnsAQuarterOverTheTurnTimeAndRests() {
        CrosshairRotation rotation = new CrosshairRotation();

        rotation.queueTurn(START, TURN_SECONDS);

        assertEquals(0, rotation.turnAngle(true, TURN_SECONDS, START), 1e-9);
        assertEquals(QUARTER / 2, rotation.turnAngle(true, TURN_SECONDS, START + seconds(TURN_SECONDS / 2)), 1e-9);
        assertEquals(QUARTER, rotation.turnAngle(true, TURN_SECONDS, START + seconds(TURN_SECONDS)), 1e-9);
        assertEquals(QUARTER, rotation.turnAngle(true, TURN_SECONDS, START + 5 * SECOND), 1e-9);
    }

    @Test
    void aSecondClickMidTurnContinuesWithoutAJumpToAHalfTurn() {
        CrosshairRotation rotation = new CrosshairRotation();
        rotation.queueTurn(START, TURN_SECONDS);
        long secondClick = START + seconds(0.1);
        double before = rotation.turnAngle(true, TURN_SECONDS, secondClick);
        double justBefore = rotation.turnAngle(true, TURN_SECONDS, secondClick - seconds(0.001));

        rotation.queueTurn(secondClick, TURN_SECONDS);

        assertEquals(before, rotation.turnAngle(true, TURN_SECONDS, secondClick), 1e-9);
        // Still turning the same way right after the click, about as fast as right before it.
        double justAfter = rotation.turnAngle(true, TURN_SECONDS, secondClick + seconds(0.001));
        assertEquals(before - justBefore, justAfter - before, 5e-4);
        assertEquals(Math.PI, rotation.turnAngle(true, TURN_SECONDS, secondClick + seconds(TURN_SECONDS)), 1e-9);
    }

    @Test
    void withClickSpinOffTheCrosshairHoldsWhereItsTurnsRest() {
        CrosshairRotation rotation = new CrosshairRotation();
        rotation.queueTurn(START, TURN_SECONDS);

        assertEquals(QUARTER, rotation.turnAngle(false, TURN_SECONDS, START + seconds(0.1)), 1e-9);

        rotation.resetTurn();
        assertEquals(0, rotation.turnAngle(true, TURN_SECONDS, START + seconds(0.2)), 1e-9);
    }

    @Test
    void manyTurnsStayWithinARevolution() {
        CrosshairRotation rotation = new CrosshairRotation();
        long now = START;
        for (int click = 0; click < 101; click++) {
            rotation.queueTurn(now, TURN_SECONDS);
            now += SECOND;
        }

        double angle = rotation.turnAngle(true, TURN_SECONDS, now);

        assertTrue(angle < 2 * Math.PI + QUARTER + 1e-9, "angle " + angle);
        assertEquals(QUARTER, angle % (2 * Math.PI), 1e-9);
    }

    private static long seconds(double seconds) {
        return Math.round(seconds * SECOND);
    }
}
