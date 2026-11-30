package cc.recte.module.impl;

import cc.recte.module.impl.anim.ModelPose;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static cc.recte.module.impl.SettingValues.set;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WalkStyleTest {
    /** A quarter of the walk cycle in: sin is 1 and cos 0, the right leg mid-swing forward. */
    private static final float QUARTER = (float) (Math.PI / 2 / 0.6662);

    private final WalkStyle walk = new WalkStyle();
    private final ModelPose pose = new ModelPose();
    private final float[] bends = new float[ModelPose.LIMBS];

    /** Vanilla's walk pose at that point, with arms and legs swung by the speed. */
    private static ModelPose vanilla(float position, float speed) {
        ModelPose pose = new ModelPose();
        float cos = (float) Math.cos(position * 0.6662f);
        pose.read(ModelPose.RIGHT_ARM, -5, 2, 0, -cos * speed, 0, 0);
        pose.read(ModelPose.LEFT_ARM, 5, 2, 0, cos * speed, 0, 0);
        pose.read(ModelPose.RIGHT_LEG, -1.9f, 12, 0.1f, cos * 1.4f * speed, 0, 0);
        pose.read(ModelPose.LEFT_LEG, 1.9f, 12, 0.1f, -cos * 1.4f * speed, 0, 0);
        return pose;
    }

    @Test
    void standingStillChangesNothing() {
        set(walk, "Style", "Zombie");
        ModelPose before = vanilla(QUARTER, 0.01f);
        pose.copyFrom(before);

        assertFalse(walk.pose(pose, QUARTER, 0.01f, bends));

        assertPoseEquals(before, pose);
    }

    @Test
    void naturalKeepsVanillaSwingAndBendsTheForwardKnee() {
        ModelPose before = vanilla(QUARTER, 1f);
        pose.copyFrom(before);

        assertTrue(walk.pose(pose, QUARTER, 1f, bends));

        assertPoseEquals(before, pose);
        assertArrayEquals(new float[] {-0.3f, -0.3f, 1.1f, 0f}, bends, 1e-5f);
    }

    @Test
    void strengthScalesTheBends() {
        set(walk, "Strength", 50.0);
        pose.copyFrom(vanilla(QUARTER, 1f));

        walk.pose(pose, QUARTER, 1f, bends);

        assertArrayEquals(new float[] {-0.15f, -0.15f, 0.55f, 0f}, bends, 1e-5f);
    }

    @Test
    void zombieHoldsTheArmsOutAtAnyStrength() {
        set(walk, "Style", "Zombie");
        set(walk, "Strength", 30.0);
        pose.copyFrom(vanilla(0f, 1f));

        walk.pose(pose, 0f, 1f, bends);

        assertEquals(-1.45f, pose.get(ModelPose.RIGHT_ARM, ModelPose.X_ROT), 1e-6f);
        assertEquals(-1.45f, pose.get(ModelPose.LEFT_ARM, ModelPose.X_ROT), 1e-6f);
        assertEquals(1.4f * 0.45f, pose.get(ModelPose.RIGHT_LEG, ModelPose.X_ROT), 1e-6f);
    }

    @Test
    void robotStepsInHalvesAndLooksStraightAhead() {
        set(walk, "Style", "Robot");
        pose.copyFrom(vanilla(QUARTER, 1f));
        pose.set(ModelPose.HEAD, ModelPose.Y_ROT, 0.6f);

        walk.pose(pose, QUARTER, 1f, bends);

        assertEquals(0f, pose.get(ModelPose.RIGHT_ARM, ModelPose.X_ROT), 1e-6f);
        assertEquals(0f, pose.get(ModelPose.HEAD, ModelPose.Y_ROT), 0f);
        assertArrayEquals(new float[] {-1.57f, -1.57f, 0f, 0f}, bends, 1e-5f);
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"Natural", "Swagger", "Robot", "Sneaky", "Hands in pockets", "Ninja run", "Zombie",
            "Bouncy", "Runway"})
    void elbowsFoldForwardAndKneesBack(String style) {
        set(walk, "Style", style);
        for (float position = 0f; position < 10f; position += 0.37f) {
            pose.copyFrom(vanilla(position, 1f));
            walk.pose(pose, position, 1f, bends);
            assertTrue(bends[0] <= 0f && bends[1] <= 0f, style + " elbows at " + position);
            assertTrue(bends[2] >= 0f && bends[3] >= 0f, style + " knees at " + position);
        }
    }

    private static void assertPoseEquals(ModelPose expected, ModelPose actual) {
        for (int part = ModelPose.HEAD; part <= ModelPose.LEFT_LEG; part++) {
            for (int axis = ModelPose.X; axis <= ModelPose.Z_ROT; axis++) {
                assertEquals(expected.get(part, axis), actual.get(part, axis), 0f, "part " + part + " axis " + axis);
            }
        }
    }
}
