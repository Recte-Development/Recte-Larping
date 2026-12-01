package cc.recte.module.impl.cosmetic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class JigglePhysicsTest {
    private final float[] motion = new float[JigglePhysics.MOTION_SIZE];

    private static void standStill(JigglePhysics physics, int tick, int hurtTime) {
        physics.update(tick, 0, 0, 0, 0f, 0f, 0f, false, hurtTime);
    }

    @Test
    void aHitSwingsTheSpringsAsTheReferenceDoes() {
        // The reference's values at t seconds after the hit, as {t, ticks after the hit, partial tick}.
        float[][] times = {{0.025f, 0, 0.5f}, {0.05f, 0, 1}, {0.10f, 1, 1}, {0.15f, 2, 1}, {0.20f, 3, 1},
                {0.30f, 5, 1}, {0.50f, 9, 1}};
        float[][] expected = {
                {0.4576f, -0.2363f, 0.4345f, 0.2172f}, {0.6808f, -0.3679f, 0.6141f, 0.3070f},
                {0.6671f, -0.3592f, 0.4794f, 0.2397f}, {0.1793f, -0.0901f, -0.0283f, -0.0142f},
                {-0.3652f, 0.1863f, -0.3150f, -0.1575f}, {-0.2101f, 0.1057f, 0.0256f, 0.0128f},
                {-0.0375f, 0.0188f, -0.0698f, -0.0349f}};
        for (int i = 0; i < times.length; i++) {
            JigglePhysics physics = new JigglePhysics();
            standStill(physics, 100, 0);
            standStill(physics, 101, 10);
            for (int tick = 1; tick <= (int) times[i][1]; tick++) {
                standStill(physics, 101 + tick, 10 - tick);
            }
            physics.sample(times[i][2], 1f, motion);
            for (int channel = 0; channel < 4; channel++) {
                assertEquals(expected[i][channel], motion[channel], 1e-3f, "t " + times[i][0] + ", channel " + channel);
            }
        }
    }

    @Test
    void standingStillHoldsStill() {
        JigglePhysics physics = new JigglePhysics();
        for (int tick = 0; tick < 5; tick++) {
            standStill(physics, tick, 0);
        }
        physics.sample(0.5f, 2.5f, motion);
        assertArrayEquals(new float[] {0, 0, 0, 0, 0.4f}, motion, 0f);
    }

    @Test
    void theShapesLagBehindTheBody() {
        JigglePhysics dropped = new JigglePhysics();
        dropped.update(0, 0, 0, 0, 0f, 0f, 0f, false, 0);
        dropped.update(1, 0, -0.625, 0, 0f, 0f, 0f, false, 0);
        dropped.sample(1, 1f, motion);
        // Up relative to a body that dropped.
        assertEquals(0.7236f, motion[JigglePhysics.CHEST_BOUNCE], 1e-3f);
        assertEquals(0.6561f, motion[JigglePhysics.BUTT_BOUNCE], 1e-3f);

        JigglePhysics started = new JigglePhysics();
        started.update(0, 0, 0, 0, 0f, 0f, 0f, false, 0);
        started.update(1, 0, 0, 0.2, 0f, 0f, 0f, false, 0);
        started.sample(1, 1f, motion);
        // Back relative to a body that set off forward.
        assertEquals(-0.2671f, motion[JigglePhysics.CHEST_SWAY], 1e-3f);
        assertEquals(-0.2275f, motion[JigglePhysics.BUTT_SWAY], 1e-3f);
    }

    @Test
    void crouchingKicksLikeTheBodyDropping() {
        JigglePhysics crouched = new JigglePhysics();
        JigglePhysics dropped = new JigglePhysics();
        float[] expected = new float[JigglePhysics.MOTION_SIZE];
        crouched.update(0, 0, 0, 0, 0f, 0f, 0f, false, 0);
        dropped.update(0, 0, 0, 0, 0f, 0f, 0f, false, 0);
        for (int tick = 1; tick <= 3; tick++) {
            crouched.update(tick, 0, 0, 0, 0f, 0f, 0f, true, 0);
            // A crouch drops the springs' frame by 1.2 units: 0.625 blocks.
            dropped.update(tick, 0, tick == 1 ? -0.625 : 0, 0, 0f, 0f, 0f, false, 0);
            crouched.sample(0.5f, 1f, motion);
            dropped.sample(0.5f, 1f, expected);
            assertArrayEquals(expected, motion, 1e-5f, "tick " + tick);
        }
        assertNotEquals(0f, motion[JigglePhysics.CHEST_BOUNCE]);
        assertEquals(0f, motion[JigglePhysics.CHEST_SWAY]);
    }

    @Test
    void swayFollowsTheBodysFacing() {
        JigglePhysics south = new JigglePhysics();
        JigglePhysics west = new JigglePhysics();
        float[] expected = new float[JigglePhysics.MOTION_SIZE];
        south.update(0, 0, 0, 0, 0f, 0f, 0f, false, 0);
        west.update(0, 0, 0, 0, 90f, 0f, 0f, false, 0);
        south.update(1, 0, 0, 0.2, 0f, 0f, 0f, false, 0);
        west.update(1, -0.2, 0, 0, 90f, 0f, 0f, false, 0);
        south.sample(0.5f, 1f, expected);
        west.sample(0.5f, 1f, motion);
        assertArrayEquals(expected, motion, 1e-6f);
        assertNotEquals(0f, motion[JigglePhysics.BUTT_SWAY]);
        assertEquals(0f, motion[JigglePhysics.CHEST_BOUNCE]);
    }

    @Test
    void repeatedUpdatesInATickChangeNothing() {
        JigglePhysics physics = new JigglePhysics();
        standStill(physics, 100, 0);
        standStill(physics, 101, 10);
        physics.sample(1, 1f, motion);
        float bounce = motion[JigglePhysics.CHEST_BOUNCE];

        standStill(physics, 101, 9);
        standStill(physics, 101, 10);
        physics.sample(1, 1f, motion);
        assertEquals(bounce, motion[JigglePhysics.CHEST_BOUNCE]);
    }

    @Test
    void aTeleportALongGapOrAnOlderTickRestartsAtRest() {
        JigglePhysics teleported = hitAt(100);
        teleported.update(101, 3, 0, 0, 0f, 0f, 0f, false, 9);
        assertAtRest(teleported);

        JigglePhysics unseen = hitAt(100);
        standStill(unseen, 111, 0);
        assertAtRest(unseen);

        JigglePhysics recreated = hitAt(100);
        standStill(recreated, 5, 0);
        assertAtRest(recreated);
    }

    @Test
    void ticksWithoutAnUpdateSwingOnWithoutKicks() {
        JigglePhysics skipped = hitAt(100);
        standStill(skipped, 104, 0);
        JigglePhysics stepped = hitAt(100);
        for (int tick = 101; tick <= 104; tick++) {
            standStill(stepped, tick, 0);
        }
        skipped.sample(0.5f, 1f, motion);
        float[] expected = new float[JigglePhysics.MOTION_SIZE];
        stepped.sample(0.5f, 1f, expected);
        assertArrayEquals(expected, motion, 1e-6f);
    }

    @Test
    void strengthScalesTheOutputAndTheLegFollowUpToACap() {
        JigglePhysics physics = hitAt(100);
        float[] single = new float[JigglePhysics.MOTION_SIZE];
        physics.sample(0.5f, 1f, single);
        physics.sample(0.5f, 2.5f, motion);
        for (int channel = 0; channel < 4; channel++) {
            assertEquals(2.5f * single[channel], motion[channel], 1e-6f, "channel " + channel);
        }
        assertEquals(0.25f, single[JigglePhysics.LEG_FOLLOW]);
        assertEquals(0.4f, motion[JigglePhysics.LEG_FOLLOW]);
    }

    private static JigglePhysics hitAt(int tick) {
        JigglePhysics physics = new JigglePhysics();
        standStill(physics, tick - 1, 0);
        standStill(physics, tick, 10);
        return physics;
    }

    private void assertAtRest(JigglePhysics physics) {
        physics.sample(1, 1f, motion);
        for (int channel = 0; channel < 4; channel++) {
            assertEquals(0f, motion[channel], "channel " + channel);
        }
    }
}
