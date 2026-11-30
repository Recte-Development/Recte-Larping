package cc.recte.module.impl;

import cc.recte.module.impl.MotionBlur.Pass;
import cc.recte.setting.Setting;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MotionBlurTest {
    private static final long FRAME = 16_000_000L;
    private static final Object VIEW = new Object();

    @Test
    void firstFrameRestartsTheTracking() {
        MotionBlur blur = new MotionBlur();

        assertEquals(Pass.NONE, blur.frame(0, 0, VIEW, FRAME));
        assertTrue(blur.restarted());
        blur.frame(0, 0, VIEW, 2 * FRAME);
        assertFalse(blur.restarted());
    }

    @Test
    void stillCameraDrawsNoStreaks() {
        MotionBlur blur = new MotionBlur();
        blur.frame(30, 10, VIEW, FRAME);

        assertEquals(Pass.NONE, blur.frame(30, 10, VIEW, 2 * FRAME));
    }

    @Test
    void turningCameraDrawsStreaks() {
        MotionBlur blur = new MotionBlur();
        blur.frame(0, 0, VIEW, FRAME);

        assertEquals(Pass.STREAKS, blur.frame(2, 0, VIEW, 2 * FRAME));
    }

    @Test
    void classicAccumulatesEveryFrame() {
        MotionBlur blur = new MotionBlur();
        set(blur, "Mode", "Classic");

        assertEquals(Pass.ACCUMULATE, blur.frame(0, 0, VIEW, FRAME));
        assertEquals(Pass.ACCUMULATE, blur.frame(0, 0, VIEW, 2 * FRAME));
    }

    @Test
    void newViewLongPauseOrBigTurnRestarts() {
        MotionBlur blur = new MotionBlur();
        blur.frame(0, 0, VIEW, FRAME);

        blur.frame(0, 0, new Object(), 2 * FRAME);
        assertTrue(blur.restarted());
        blur.frame(0, 0, VIEW, 3 * FRAME);
        blur.frame(0, 0, VIEW, 3 * FRAME + 300_000_000L);
        assertTrue(blur.restarted());
        blur.frame(0, 0, VIEW, 4 * FRAME + 300_000_000L);
        blur.frame(90, 0, VIEW, 5 * FRAME + 300_000_000L);
        assertTrue(blur.restarted());
    }

    @Test
    void turnAcrossTheYawSeamIsSmall() {
        MotionBlur blur = new MotionBlur();
        blur.frame(179, 0, VIEW, FRAME);

        blur.frame(-179, 0, VIEW, 2 * FRAME);

        assertFalse(blur.restarted());
    }

    @Test
    void stillCameraReprojectsToItself() {
        MotionBlur blur = new MotionBlur();
        blur.frame(40, -20, VIEW, FRAME);
        blur.frame(40, -20, VIEW, 2 * FRAME);
        float[] out = new float[24];

        blur.uniforms(out, 1, 1920, 1080, true);

        for (int i = 0; i < 16; i++) {
            assertEquals(i % 5 == 0 ? 1 : 0, out[i], 1e-6, "matrix entry " + i);
        }
    }

    @Test
    void reprojectionTurnsTheViewByTheTurnDuringTheShutter() {
        MotionBlur blur = new MotionBlur();
        // Turning right at 60 degrees per second long enough for the smoothing to settle.
        for (int frame = 1; frame <= 60; frame++) {
            blur.frame(frame * 60f * FRAME / 1e9f, 0, VIEW, frame * FRAME);
        }
        float[] out = new float[24];

        blur.uniforms(out, 1, 100, 100, true);

        // The centre ray (0, 0, -1) seen from the earlier view; Strength 0.5 keeps the shutter open 1/60 s.
        double x = -out[8];
        double z = -out[10];
        assertEquals(1.0, Math.toDegrees(Math.atan2(Math.abs(x), -z)), 0.01);
    }

    @Test
    void uniformsCarryLensAndPixelSizes() {
        MotionBlur blur = new MotionBlur();
        blur.frame(0, 0, VIEW, FRAME);
        blur.frame(0, 0, VIEW, 2 * FRAME);
        float[] out = new float[24];

        blur.uniforms(out, 0.5f, 1920, 1080, false);

        assertEquals(0.5f * 1920 / 1080, out[16], 1e-6);
        assertEquals(0.5f, out[17], 1e-6);
        assertEquals(0.12f, out[18], 1e-6);
        assertEquals(12, out[19]);
        assertEquals(1f / 1920, out[20], 1e-9);
        assertEquals(1f / 1080, out[21], 1e-9);
        assertEquals(0, out[22]);
        assertEquals(1, out[23]);
    }

    @Test
    void historyFadesWithFrameTimeAndStrength() {
        MotionBlur blur = new MotionBlur();
        set(blur, "Quality", "High");
        blur.frame(0, 0, VIEW, FRAME);
        blur.frame(0, 0, VIEW, 2 * FRAME);
        float[] out = new float[24];

        blur.uniforms(out, 1, 10, 10, true);

        assertEquals(20, out[19]);
        assertEquals(Math.exp(-0.016 / 0.05), out[22], 1e-5);
        assertEquals(0, out[23]);
    }

    @SuppressWarnings("unchecked")
    private static <T> void set(MotionBlur blur, String name, T value) {
        for (Setting<?> setting : blur.settings()) {
            if (setting.name().equals(name)) {
                ((Setting<T>) setting).set(value);
                return;
            }
        }
        throw new IllegalArgumentException("No setting " + name);
    }
}
