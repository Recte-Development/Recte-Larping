package cc.recte.module.impl.player;

import org.junit.jupiter.api.Test;

import static cc.recte.module.impl.player.Points.apply;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DroppedItemMotionTest {
    private static final float FLAT_DEPTH = 1 / 32f;
    private static final float FLAT_HEIGHT = 0.5f;
    private static final float BLOCK_SIZE = 0.25f;
    private static final float GROUND_GAP = 0.01f;
    private static final float SEED = 1.0f;

    @Test
    void flatItemsFirstSeenOnTheGroundLieFlatOnIt() {
        DroppedItemMotion motion = new DroppedItemMotion();
        motion.update(40, true, false, false, FLAT_DEPTH, FLAT_HEIGHT, SEED);

        Transform pose = motion.copy(0, 0, 0);

        assertArrayEquals(new float[] {0, GROUND_GAP + FLAT_DEPTH / 2, 0}, apply(pose, 0, 0, 0), 1e-6f);
        assertEquals(0, tilt(pose, 0, 0, 1), 1e-3);
    }

    @Test
    void blockItemsFirstSeenOnTheGroundStandOnTheirBase() {
        DroppedItemMotion motion = new DroppedItemMotion();
        motion.update(40, true, false, false, BLOCK_SIZE, BLOCK_SIZE, SEED);

        Transform pose = motion.copy(0, 0, 0);

        assertArrayEquals(new float[] {0, GROUND_GAP + BLOCK_SIZE / 2, 0}, apply(pose, 0, 0, 0), 1e-6f);
        assertEquals(0, tilt(pose, 0, 1, 0), 1e-3);
    }

    @Test
    void tumblesInTheAirThenEasesFlatAfterLanding() {
        DroppedItemMotion motion = new DroppedItemMotion();
        float ticks = 0;
        motion.update(ticks, false, false, false, FLAT_DEPTH, FLAT_HEIGHT, SEED);
        double tiltBeforeLanding = 0;
        while (tiltBeforeLanding < 30) {
            ticks += 0.5f;
            assertTrue(ticks < 40, "never tilted 30 degrees while falling");
            motion.update(ticks, false, false, false, FLAT_DEPTH, FLAT_HEIGHT, SEED);
            tiltBeforeLanding = tilt(motion.copy(0, 0, 0), 0, 0, 1);
        }

        motion.update(ticks + 0.5f, true, false, false, FLAT_DEPTH, FLAT_HEIGHT, SEED);
        double tiltAfterOneFrame = tilt(motion.copy(0, 0, 0), 0, 0, 1);
        assertTrue(tiltAfterOneFrame < tiltBeforeLanding && tiltAfterOneFrame > tiltBeforeLanding * 0.6,
                "one frame after landing the tilt went from " + tiltBeforeLanding + " to " + tiltAfterOneFrame);

        for (int frame = 2; frame <= 40; frame++) {
            motion.update(ticks + frame * 0.5f, true, false, false, FLAT_DEPTH, FLAT_HEIGHT, SEED);
        }
        assertEquals(0, tilt(motion.copy(0, 0, 0), 0, 0, 1), 0.01);
    }

    @Test
    void blockItemsSettleOntoTheNearestFace() {
        DroppedItemMotion motion = new DroppedItemMotion();
        motion.update(0, false, false, false, BLOCK_SIZE, BLOCK_SIZE, SEED);
        for (int frame = 1; frame <= 7; frame++) {
            motion.update(frame * 0.5f, false, false, false, BLOCK_SIZE, BLOCK_SIZE, SEED);
        }
        for (int frame = 8; frame <= 60; frame++) {
            motion.update(frame * 0.5f, true, false, false, BLOCK_SIZE, BLOCK_SIZE, SEED);
        }

        Transform pose = motion.copy(0, 0, 0);
        double faceTilt = Math.min(Math.min(tilt(pose, 1, 0, 0), tilt(pose, 0, 1, 0)), tilt(pose, 0, 0, 1));
        assertEquals(0, faceTilt, 0.01);
    }

    @Test
    void floatingItemsRockAFewDegreesAndBob() {
        DroppedItemMotion motion = new DroppedItemMotion();
        double maxTilt = 0;
        float lowest = Float.MAX_VALUE;
        float highest = -Float.MAX_VALUE;
        for (int frame = 0; frame <= 400; frame++) {
            motion.update(frame * 0.5f, false, true, false, FLAT_DEPTH, FLAT_HEIGHT, SEED);
            Transform pose = motion.copy(0, 0, 0);
            maxTilt = Math.max(maxTilt, tilt(pose, 0, 0, 1));
            float height = apply(pose, 0, 0, 0)[1];
            lowest = Math.min(lowest, height);
            highest = Math.max(highest, height);
        }

        assertTrue(maxTilt > 2 && maxTilt < 7, "rocked up to " + maxTilt + " degrees");
        float rest = GROUND_GAP + FLAT_DEPTH / 2;
        assertTrue(lowest >= rest - 0.0201f && highest <= rest + 0.0201f && highest - lowest > 0.02f,
                "bobbed between " + lowest + " and " + highest);
    }

    @Test
    void laterCopiesPileOnTheFirst() {
        DroppedItemMotion motion = new DroppedItemMotion();
        motion.update(40, true, false, false, FLAT_DEPTH, FLAT_HEIGHT, SEED);

        for (int copy = 1; copy < 5; copy++) {
            float[] center = apply(motion.copy(copy, 0, 0), 0, 0, 0);
            assertEquals(GROUND_GAP + FLAT_DEPTH / 2 + copy * FLAT_DEPTH * 1.5f, center[1], 1e-6f);
            assertTrue(Math.abs(center[0]) <= 0.075f && Math.abs(center[2]) <= 0.075f, "copy " + copy + " strayed");
            assertEquals(0, tilt(motion.copy(copy, 0, 0), 0, 0, 1), 1e-3);
        }
    }

    @Test
    void twoDFacesTheCameraStandingOnTheGround() {
        DroppedItemMotion motion = new DroppedItemMotion();
        motion.update(40, true, false, true, FLAT_DEPTH, FLAT_HEIGHT, SEED);
        float yaw = 30;
        float pitch = 20;

        Transform pose = motion.copy(0, yaw, pitch);

        assertArrayEquals(new float[] {0, GROUND_GAP + FLAT_HEIGHT * 1.1f / 2, 0}, apply(pose, 0, 0, 0), 1e-6f);
        double yawRadians = Math.toRadians(yaw);
        double pitchRadians = Math.toRadians(pitch);
        float[] towardCamera = {(float) (Math.sin(yawRadians) * Math.cos(pitchRadians)), (float) Math.sin(pitchRadians),
                (float) (-Math.cos(yawRadians) * Math.cos(pitchRadians))};
        assertArrayEquals(towardCamera, direction(pose, 0, 0, 1), 1e-5f);
    }

    @Test
    void aLongGapTumblesFiveTicksAndTimeGoingBackHoldsStill() {
        DroppedItemMotion fiveTicks = new DroppedItemMotion();
        fiveTicks.update(0, false, false, false, FLAT_DEPTH, FLAT_HEIGHT, SEED);
        fiveTicks.update(5, false, false, false, FLAT_DEPTH, FLAT_HEIGHT, SEED);
        float[] expected = elements(fiveTicks.copy(0, 0, 0));

        DroppedItemMotion motion = new DroppedItemMotion();
        motion.update(0, false, false, false, FLAT_DEPTH, FLAT_HEIGHT, SEED);
        motion.update(1000, false, false, false, FLAT_DEPTH, FLAT_HEIGHT, SEED);
        assertArrayEquals(expected, elements(motion.copy(0, 0, 0)), 1e-6f);

        motion.update(500, false, false, false, FLAT_DEPTH, FLAT_HEIGHT, SEED);
        assertArrayEquals(expected, elements(motion.copy(0, 0, 0)), 0f);
    }

    /** A copy of the shared transform's elements, which the next copy() call overwrites. */
    private static float[] elements(Transform pose) {
        float[] elements = new float[16];
        for (int i = 0; i < 16; i++) {
            elements[i] = pose.get(i % 4, i / 4);
        }
        return elements;
    }

    private static float[] direction(Transform pose, float x, float y, float z) {
        float[] origin = apply(pose, 0, 0, 0);
        float[] tip = apply(pose, x, y, z);
        return new float[] {tip[0] - origin[0], tip[1] - origin[1], tip[2] - origin[2]};
    }

    /** Degrees between the model axis and the vertical, either way up. */
    private static double tilt(Transform pose, float x, float y, float z) {
        float[] axis = direction(pose, x, y, z);
        double length = Math.sqrt(axis[0] * axis[0] + axis[1] * axis[1] + axis[2] * axis[2]);
        return Math.toDegrees(Math.acos(Math.min(1, Math.abs(axis[1]) / length)));
    }
}
