package cc.recte.module.impl;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GuiAnimationTest {
    private static final long MS = 1_000_000L;

    @Test
    void containersGrowFromEightySixPercentWithAnOvershoot() {
        GuiAnimation animation = new GuiAnimation();

        assertEquals(0.86f, animation.containerScale(0, 0), 1.0E-6f);
        assertTrue(animation.containerScale(0, 420 * MS) > 1.0f);
        assertEquals(1.0f, animation.containerScale(0, 600 * MS), 1.0E-6f);
        assertEquals(1.0f, animation.containerScale(0, 5_000 * MS), 1.0E-6f);

        SettingValues.set(animation, "Speed", 0.2);
        assertEquals(1.0f, animation.containerScale(0, 200 * MS), 1.0E-6f);
    }

    @Test
    void towardCenterFindsThePointUnderTheScaledCursor() {
        double drawn = 100 + (130 - 100) * 0.9;

        assertEquals(130, GuiAnimation.towardCenter(drawn, 100, 0.9f), 1.0E-4);
        assertEquals(100, GuiAnimation.towardCenter(100, 100, 0.5f), 1.0E-9);
    }

    @Test
    void hoveredItemsGrowAndShrinkBack() {
        GuiAnimation animation = new GuiAnimation();
        Object slot = new Object();
        assertEquals(1.0f, animation.slotScale(slot, true, 0));

        float scale = 1f;
        for (int frame = 1; frame <= 60; frame++) {
            scale = animation.slotScale(slot, true, frame * 16 * MS);
        }
        assertEquals(1.12f, scale, 0.005f);

        float shrinking = animation.slotScale(slot, false, 61 * 16 * MS);
        assertTrue(shrinking < scale && shrinking > 1f, "scale " + shrinking);
    }

    @Test
    void chatLinesSlideInOverNineTicks() {
        assertEquals(0f, GuiAnimation.chatEntry(0));
        assertEquals(1f, GuiAnimation.chatEntry(9));
        assertEquals(1f, GuiAnimation.chatEntry(40));
        assertEquals(-8f, GuiAnimation.chatSlide(0f));
        assertEquals(0f, GuiAnimation.chatSlide(1f), 1.0E-6f);
    }

    @Test
    void chunkCurvesShapeTheFadeIn() {
        GuiAnimation animation = new GuiAnimation();
        assertEquals(0.9375f, animation.chunkVisibility(300), 1.0E-6f);
        SettingValues.set(animation, "Chunk Animation", "Circ");
        assertEquals((float) Math.sqrt(0.75), animation.chunkVisibility(300), 1.0E-6f);
        SettingValues.set(animation, "Chunk Animation", "Sine");
        assertEquals((float) Math.sin(Math.PI / 4), animation.chunkVisibility(300), 1.0E-6f);
        SettingValues.set(animation, "Chunk Animation", "Cubic");
        assertEquals(0.875f, animation.chunkVisibility(300), 1.0E-6f);

        assertEquals(0f, animation.chunkVisibility(-50), 1.0E-6f);
        assertEquals(1f, animation.chunkVisibility(600), 1.0E-6f);
    }

    @Test
    void chunksAnimateOnlyWithNativeChunksOff() {
        GuiAnimation animation = new GuiAnimation();
        assertFalse(animation.animatesChunks());

        SettingValues.set(animation, "Chunk Update", false);
        assertTrue(animation.animatesChunks());
    }

    @Test
    void perspectiveSwitchesSnapWhileTheOptionIsOff() {
        GuiAnimation animation = new GuiAnimation();

        assertEquals(1f, animation.perspectiveProgress(1, true));
        assertEquals(0f, animation.perspectiveProgress(0, false));
    }

    @Test
    void perspectiveSwitchesEaseTheDistance() {
        GuiAnimation animation = new GuiAnimation();
        SettingValues.set(animation, "Perspective Change", true);

        assertEquals(0f, animation.perspectiveProgress(0, false));
        float leaving = animation.perspectiveProgress(1, true);
        assertTrue(leaving < 0.2f, "progress " + leaving);
    }

    @Test
    void switchingBetweenThirdPersonViewsZoomsOutAgain() {
        GuiAnimation animation = new GuiAnimation();
        SettingValues.set(animation, "Perspective Change", true);

        assertEquals(1f, animation.perspectiveProgress(1, true));
        assertEquals(1f, animation.perspectiveProgress(1, true));
        float front = animation.perspectiveProgress(2, true);
        assertTrue(front < 0.2f, "progress " + front);
    }

    @Test
    void aSwitchMadeForThePlayerSkipsTheEase() {
        GuiAnimation animation = new GuiAnimation();
        SettingValues.set(animation, "Perspective Change", true);
        assertEquals(0f, animation.perspectiveProgress(0, false));

        animation.skipPerspectiveEase(1);
        assertEquals(1f, animation.perspectiveProgress(1, true));
        animation.skipPerspectiveEase(0);
        assertEquals(0f, animation.perspectiveProgress(0, false));
    }

    @Test
    void smoothCameraTurnsPerspectiveEasingOff() {
        GuiAnimation animation = new GuiAnimation();
        SettingValues.set(animation, "Perspective Change", true);
        SmoothCamera camera = new SmoothCamera();
        camera.setEnabled(true);
        try {
            assertFalse(animation.easesPerspective());
        } finally {
            camera.setEnabled(false);
        }
        assertTrue(animation.easesPerspective());
    }

    @Test
    void fieldOfViewSmoothsOnlyWithCameraZoom() {
        GuiAnimation animation = new GuiAnimation();
        assertEquals(90f, animation.smoothFov(90f, 0));

        SettingValues.set(animation, "Camera Zoom", true);
        assertEquals(70f, animation.smoothFov(70f, 0));
        float eased = animation.smoothFov(90f, 100 * MS);
        assertEquals(70f + 20f * (float) (1 - Math.exp(-1.2)), eased, 1.0E-3f);
    }

    @Test
    void playerListSlidesInWhileItsKeyIsHeld() {
        GuiAnimation animation = new GuiAnimation();
        float first = animation.playerListProgress(true);
        assertTrue(first >= 0f && first < 0.5f, "progress " + first);
    }

    @Test
    void activeIsNullWhileOff() {
        GuiAnimation animation = new GuiAnimation();
        assertNull(GuiAnimation.active());

        animation.setEnabled(true);
        assertSame(animation, GuiAnimation.active());
        animation.setEnabled(false);
    }
}
