package cc.recte.module.impl.terrain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SnowTrailTest {
    private final float[] out = new float[SnowTrail.FLOATS];

    @Test
    void storesAFootstepEveryHalfBlockWalked() {
        SnowTrail trail = new SnowTrail();
        trail.record(0, 64, 0, true, 0, 12);
        trail.record(0.2, 64, 0, true, 0.05, 12);
        trail.record(0.5, 64, 0, true, 0.1, 12);

        assertEquals(2, trail.size());
    }

    @Test
    void footstepsExpireAfterTheTrailTime() {
        SnowTrail trail = new SnowTrail();
        trail.record(0, 64, 0, true, 0, 2);
        trail.record(1, 64, 0, true, 1, 2);
        trail.record(2, 64, 0, true, 2.5, 2);

        assertEquals(2, trail.size());
    }

    @Test
    void teleportsStartANewTrail() {
        SnowTrail trail = new SnowTrail();
        trail.record(0, 64, 0, true, 0, 12);
        trail.record(1, 64, 0, true, 1, 12);
        trail.record(10, 64, 0, true, 2, 12);

        assertEquals(1, trail.size());
    }

    @Test
    void writesTracksAroundTheCameraWithFadingStrength() {
        SnowTrail trail = new SnowTrail();
        trail.record(10, 64, 10, true, 0, 10);
        trail.record(11, 64, 10, false, 8, 10);

        trail.write(out, 0, 10, 65, 10, 11, 64, 10, 8, 10, true);

        // The footstep at 80% of its life, and no current position while airborne.
        assertEquals(1f, out[0]);
        assertEquals(0f, out[8]);
        assertEquals(-1f, out[9]);
        assertEquals(0f, out[10]);
        assertEquals(0.2f / 0.35f, out[11], 1e-5);
        assertEquals(-1.8f, out[4], 1e-6);
        assertEquals(-1.8f, out[5], 1e-6);
        assertEquals(1.8f, out[6], 1e-6);
        assertEquals(1.8f, out[7], 1e-6);
    }

    @Test
    void theCurrentPositionCountsFullyWhileWalking() {
        SnowTrail trail = new SnowTrail();
        trail.record(0, 64, 0, true, 0, 10);

        trail.write(out, 0, 0, 65, 0, 0.25, 64, 0, 0, 10, true);

        assertEquals(2f, out[0]);
        assertEquals(0.25f, out[8]);
        assertEquals(1f, out[11]);
        assertEquals(1f, out[15]);
    }

    @Test
    void inactiveTrailsWriteNothing() {
        SnowTrail trail = new SnowTrail();
        trail.record(0, 64, 0, true, 0, 10);
        out[8] = 5f;

        trail.write(out, 0, 0, 65, 0, 0, 64, 0, 0, 10, false);

        assertEquals(0f, out[0]);
        assertEquals(0f, out[8]);
        assertEquals(0f, out[4]);
    }
}
