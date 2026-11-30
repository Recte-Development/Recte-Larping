package cc.recte.gui.menu;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GooStateTest {
    private static final long MILLI = 1_000_000L;
    private static final float UNIT = 1.65f;

    /** A label box from (100, 100) to (180, 118). */
    private static void update(GooState state, long millis, boolean motion, float mouseX, float mouseY,
                               boolean nearest, double otherDistance) {
        boolean active = mouseX >= 0f && mouseY >= 0f;
        state.update(millis * MILLI, active, motion, mouseX, mouseY, 100f, 100f, 180f, 118f, nearest, otherDistance,
                UNIT);
    }

    @ParameterizedTest(name = "{0} px -> {1}")
    @CsvSource({"0, 1", "28, 0.5", "56, 0", "90, 0"})
    void nearnessFallsSmoothlyToNothingAt56Pixels(double distance, double expected) {
        assertEquals(expected, GooState.nearness(distance), 1e-9);
    }

    @Test
    void withMotionOffEverythingJumpsToItsTarget() {
        GooState state = new GooState();
        update(state, 1, false, 140f, 109f, true, Double.POSITIVE_INFINITY);

        assertEquals(1.0, state.near(), 1e-9);
        assertEquals(1.0, state.drop(), 1e-9);
        assertEquals(140f, state.pointerX(), 0f);

        update(state, 2, false, -1f, -1f, false, Double.POSITIVE_INFINITY);
        assertEquals(0.0, state.near(), 0.0);
        assertEquals(0.0, state.drop(), 0.0);
    }

    @Test
    void onlyTheNearestLabelGrowsADroplet() {
        GooState state = new GooState();
        update(state, 1, false, 140f, 109f, false, Double.POSITIVE_INFINITY);

        assertEquals(1.0, state.near(), 1e-9);
        assertEquals(0.0, state.drop(), 0.0);
    }

    @Test
    void theDropletShrinksAsAnotherLabelComesNear() {
        GooState state = new GooState();
        double halfway = 3.0 + 4.6 * UNIT * 0.5;
        update(state, 1, false, 140f, 109f, true, halfway);

        assertEquals(0.5, state.drop(), 1e-6);
    }

    @Test
    void withMotionTheNearnessEasesOutWith110MillisecondsToFall() {
        GooState state = new GooState();
        update(state, 1000, true, 140f, 109f, true, Double.POSITIVE_INFINITY);
        assertEquals(1.0, state.near(), 1e-9);

        update(state, 1110, true, 400f, 400f, true, Double.POSITIVE_INFINITY);

        assertEquals(Math.exp(-1.0), state.near(), 1e-6);
    }

    @Test
    void thePointerCopyTrailsWith45MillisecondsOnceTheGooIsThere() {
        GooState state = new GooState();
        update(state, 1000, true, 140f, 109f, true, Double.POSITIVE_INFINITY);

        update(state, 1045, true, 150f, 109f, true, Double.POSITIVE_INFINITY);

        assertEquals(140f + 10f * (1f - (float) Math.exp(-1.0)), state.pointerX(), 1e-3f);
    }

    @Test
    void theDropletGoesToTheLabelUnderThePointerElseTheNearestOne() {
        double[] distances = {40.0, 6.0, 0.0};

        assertEquals(0, GooState.nearest(new boolean[] {true, false, false}, distances));
        assertEquals(2, GooState.nearest(new boolean[] {false, false, false}, distances));
        assertEquals(-1, GooState.nearest(new boolean[0], new double[0]));
        assertEquals(0.0, GooState.otherDistance(distances, 1), 0.0);
        assertEquals(Double.POSITIVE_INFINITY, GooState.otherDistance(new double[] {5.0}, 0), 0.0);
    }

    @Test
    void anInactivePointerLeavesItsCopyWhereItWas() {
        GooState state = new GooState();
        update(state, 1, false, 140f, 109f, true, Double.POSITIVE_INFINITY);

        update(state, 2, false, -1f, -1f, true, Double.POSITIVE_INFINITY);

        assertEquals(140f, state.pointerX(), 0f);
        assertEquals(109f, state.pointerY(), 0f);
    }
}
