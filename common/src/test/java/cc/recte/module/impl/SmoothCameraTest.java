package cc.recte.module.impl;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SmoothCameraTest {
    private static final Object LEVEL = new Object();
    private static final Object PLAYER = new Object();
    private static final Object THIRD_PERSON = "third person";

    @Test
    void firstPersonIsLeftAloneUnlessEnabled() {
        SmoothCamera camera = new SmoothCamera();
        assertFalse(camera.follow(LEVEL, PLAYER, "first person", true, 0, 64, 0));

        ModuleSettings.set(camera, "Enable First POV", true);
        assertTrue(camera.follow(LEVEL, PLAYER, "first person", true, 0, 64, 0));
    }

    @Test
    void thePivotTrailsOrdinaryMovement() {
        SmoothCamera camera = new SmoothCamera();
        camera.follow(LEVEL, PLAYER, THIRD_PERSON, false, 0, 64, 0);
        camera.follow(LEVEL, PLAYER, THIRD_PERSON, false, 1, 64, 0);

        assertTrue(camera.x() < 1, "x " + camera.x());
    }

    @Test
    void teleportsAndNewLevelsMoveThePivotAtOnce() {
        SmoothCamera camera = new SmoothCamera();
        camera.follow(LEVEL, PLAYER, THIRD_PERSON, false, 0, 64, 0);
        camera.follow(LEVEL, PLAYER, THIRD_PERSON, false, 100, 64, 0);
        assertEquals(100, camera.x());

        camera.follow(new Object(), PLAYER, THIRD_PERSON, false, 101, 64, 0);
        assertEquals(101, camera.x());
    }

    @Test
    void switchingPerspectiveStartsOverUnlessTurnedOff() {
        SmoothCamera camera = new SmoothCamera();
        camera.follow(LEVEL, PLAYER, THIRD_PERSON, false, 0, 64, 0);
        camera.follow(LEVEL, PLAYER, "front view", false, 1, 64, 0);
        assertEquals(1, camera.x());

        ModuleSettings.set(camera, "Reset On Perspective", false);
        camera.follow(LEVEL, PLAYER, "front view", false, 0, 64, 0);
        camera.follow(LEVEL, PLAYER, THIRD_PERSON, false, 1, 64, 0);
        assertTrue(camera.x() < 1, "x " + camera.x());
    }
}
