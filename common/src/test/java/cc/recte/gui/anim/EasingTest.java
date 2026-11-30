package cc.recte.gui.anim;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EasingTest {
    @ParameterizedTest
    @EnumSource(Easing.class)
    void mapsZeroToZeroAndOneToOne(Easing easing) {
        assertEquals(0.0, easing.apply(0.0), 1e-12);
        assertEquals(1.0, easing.apply(1.0), 1e-12);
    }

    @ParameterizedTest
    @EnumSource(Easing.class)
    void clampsInputsOutsideTheUnitInterval(Easing easing) {
        assertEquals(0.0, easing.apply(-3.0), 1e-12);
        assertEquals(1.0, easing.apply(7.5), 1e-12);
    }

    @ParameterizedTest
    @EnumSource(value = Easing.class, names = "BACK_OUT", mode = EnumSource.Mode.EXCLUDE)
    void neverDecreases(Easing easing) {
        double previous = easing.apply(0.0);
        for (int step = 1; step <= 1000; step++) {
            double value = easing.apply(step / 1000.0);
            assertTrue(value >= previous - 1e-12, easing + " fell at " + step / 1000.0);
            previous = value;
        }
    }

    @Test
    void backOutOvershootsThenSettles() {
        double peak = 0.0;
        for (int step = 0; step <= 1000; step++) {
            peak = Math.max(peak, Easing.BACK_OUT.apply(step / 1000.0));
        }
        assertEquals(1.0998, peak, 1e-3);
    }

    @Test
    void halfwayValuesMatchTheReferenceFormulas() {
        assertEquals(0.875, Easing.CUBIC_OUT.apply(0.5), 1e-12);
        assertEquals(0.5, Easing.SMOOTHSTEP.apply(0.5), 1e-12);
        assertEquals(0.5, Easing.SMOOTHERSTEP.apply(0.5), 1e-12);
        assertEquals(0.75, Easing.QUAD_OUT.apply(0.5), 1e-12);
        assertEquals(Math.sqrt(0.5), Easing.SINE_OUT.apply(0.5), 1e-12);
    }
}
