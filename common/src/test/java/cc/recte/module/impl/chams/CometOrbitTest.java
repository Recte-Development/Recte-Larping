package cc.recte.module.impl.chams;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CometOrbitTest {
    private final CometOrbit orbit = new CometOrbit();

    @Test
    void cometsSitAThirdOfATurnApart() {
        orbit.update(0, 0.25, 0.5, 0.24);

        assertEquals(0.5, orbit.head(0, 0), 1e-9);
        assertEquals(0.5, orbit.head(0, 1), 1e-9);
        assertEquals(0, orbit.head(0, 2), 1e-9);
        double third = Math.PI * 2 / 3;
        assertEquals(Math.cos(third) * 0.5, orbit.head(1, 0), 1e-9);
        assertEquals(0.5 + 0.5 * Math.sin(third), orbit.head(1, 1), 1e-9);
        assertEquals(Math.sin(2 * third) * 0.5, orbit.head(2, 2), 1e-9);
    }

    @Test
    void turnsAtTheOrbitSpeedAndBobsMoreSlowly() {
        orbit.update(0, 0.25, 0.5, 0.24);
        orbit.update(1, 0.25, 0.5, 0.24);

        assertEquals(0, orbit.head(0, 0), 1e-9, "a quarter turn in a second");
        assertEquals(0.5, orbit.head(0, 2), 1e-9);
        assertEquals(0.5 + 0.5 * Math.sin(Math.PI / 2 * 0.65), orbit.head(0, 1), 1e-9);
    }

    @Test
    void samplesEvery120thOfASecondWithTheRadiusInBetween() {
        orbit.update(0, 0, 0.5, 1);
        // Just past the twelfth step, so rounding cannot drop it.
        orbit.update(0.1 + 1e-9, 0, 1.5, 1);

        assertEquals(13, orbit.sampleCount(), "the first and twelve more");
        assertEquals(0.05, orbit.sampleTime(6), 1e-9);
        assertEquals(1, orbit.sample(0, 6, 0), 1e-6, "halfway, the radius is halfway");
    }

    @Test
    void dropsSamplesOlderThanTheTrail() {
        orbit.update(0, 0.5, 0.5, 0.05);
        orbit.update(0.2, 0.5, 0.5, 0.05);

        assertTrue(orbit.sampleCount() <= 7, "about 0.05 s of samples, got " + orbit.sampleCount());
        assertTrue(0.2 - orbit.sampleTime(0) <= 0.05 + 1e-9);
    }

    @Test
    void keepsTheNewestSamplesWhenTheBufferIsFull() {
        orbit.update(0, 0.5, 0.5, 10);
        for (int i = 1; i <= 40; i++) {
            orbit.update(i * 0.1, 0.5, 0.5, 10);
        }

        assertEquals(CometOrbit.CAPACITY, orbit.sampleCount());
        assertEquals(4, orbit.sampleTime(CometOrbit.CAPACITY - 1), 1 / 120.0, "the newest is within a step of now");
        assertEquals(4 - 255 / 120.0, orbit.sampleTime(0), 1 / 120.0);
    }

    @Test
    void startsOverWhenTheClockGoesBackOrSkipsMoreThanASecond() {
        orbit.update(5, 1, 0.5, 0.5);
        orbit.update(5.15, 1, 0.5, 0.5);
        assertEquals(1, orbit.fadeIn(5.15), 1e-9);

        orbit.update(5.1, 1, 0.5, 0.5);
        assertEquals(1, orbit.sampleCount());
        assertEquals(0, orbit.fadeIn(5.1), 1e-9);
        assertEquals(0.5, orbit.head(0, 0), 1e-9, "the angle starts over too");

        orbit.update(6.2, 1, 0.5, 0.5);
        assertEquals(1, orbit.sampleCount(), "a gap of 1.1 s");
    }

    @Test
    void fadesInOverAFewFrames() {
        assertEquals(0, orbit.fadeIn(3), "before the first update");

        orbit.update(3, 1, 0.5, 0.5);

        assertEquals(0.5, orbit.fadeIn(3.075), 1e-9);
        assertEquals(1, orbit.fadeIn(4), 1e-9);
    }
}
