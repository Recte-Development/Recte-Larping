package cc.recte.module.impl;

import cc.recte.setting.Setting;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FogTest {
    private static final long FRAME = 50_000_000L;

    @Test
    void parametersFollowTheSettings() {
        Fog fog = new Fog();
        float[] out = new float[16];

        fog.passParameters(out, 40, 0.5f, 0.6f, 0.7f, 0, 0, 1, false);

        assertEquals(40, out[0]);
        assertEquals(1 / 256f, out[1]);
        assertEquals(0, out[2]);
        assertEquals(0, out[4]);
        assertEquals(48, out[5]);
        assertEquals(1, out[6]);
        assertEquals(0.5f, out[7], 1e-6);
        assertEquals(0.5f, out[8]);
        assertEquals(0.6f, out[9]);
        assertEquals(0.7f, out[10]);
        assertEquals(0.45f, out[11], 1e-6);
    }

    @Test
    void endDistanceStaysEightBlocksPastTheStart() {
        Fog fog = new Fog();
        set(fog, "Start Distance", 100.0);
        float[] out = new float[16];

        fog.passParameters(out, 0, 0, 0, 0, 0, 0, 1, false);

        assertEquals(108, out[5]);
    }

    @Test
    void customColorReplacesTheNativeFogColor() {
        Fog fog = new Fog();
        set(fog, "Color", "Custom");
        float[] out = new float[16];

        fog.passParameters(out, 0, 0.1f, 0.2f, 0.3f, 0, 0, 1, true);

        assertEquals(0xB9 / 255f, out[8]);
        assertEquals(0xC7 / 255f, out[9]);
        assertEquals(0xD9 / 255f, out[10]);
        assertEquals(1, out[2]);
    }

    @Test
    void sunPointsUpAtNoonAndItsGlowFadesAtNightAndInRain() {
        Fog fog = new Fog();
        float[] out = new float[16];

        fog.passParameters(out, 0, 0, 0, 0, 0, 0, 1, false);
        assertEquals(0, out[12], 1e-6);
        assertEquals(1, out[13], 1e-6);
        assertEquals(1, out[15], 1e-6);

        fog.passParameters(out, 0, 0, 0, 0, 0, 1, 1, false);
        assertEquals(0.15f, out[15], 1e-6);

        fog.passParameters(out, 0, 0, 0, 0, (float) Math.PI, 0, 1, false);
        assertEquals(0, out[15], 1e-6);
    }

    @Test
    void afternoonSunIsInTheWest() {
        Fog fog = new Fog();
        float[] out = new float[16];

        fog.passParameters(out, 0, 0, 0, 0, (float) Math.toRadians(45), 0, 1, false);

        assertTrue(out[12] < 0);
    }

    @Test
    void fadeMovesTowardTheSkyLightAtTheReferenceRate() {
        Fog fog = new Fog();
        fog.setEnabled(true);

        assertEquals(1, fog.updateFade(0, FRAME), 1e-6);
        assertEquals(0.96, fog.updateFade(0, 2 * FRAME), 1e-6);
        for (int frame = 3; frame < 100; frame++) {
            fog.updateFade(0, frame * FRAME);
        }
        assertEquals(0, fog.updateFade(0, 100 * FRAME), 1e-6);
        assertEquals(0.04, fog.updateFade(15, 101 * FRAME), 1e-6);
    }

    @Test
    void dimSkyLightGivesPartialFog() {
        Fog fog = new Fog();
        fog.setEnabled(true);
        for (int frame = 1; frame < 100; frame++) {
            fog.updateFade(8, frame * FRAME);
        }

        assertEquals(5 / 7.0, fog.updateFade(8, 100 * FRAME), 1e-6);
    }

    @Test
    void unloadedCameraChunkHoldsTheFade() {
        Fog fog = new Fog();
        fog.setEnabled(true);
        fog.updateFade(0, FRAME);
        float held = fog.updateFade(0, 2 * FRAME);

        assertEquals(held, fog.updateFade(-1, 3 * FRAME), 1e-6);
    }

    @Test
    void fadeUndergroundOffKeepsFullFog() {
        Fog fog = new Fog();
        fog.setEnabled(true);
        set(fog, "Fade Underground", false);
        fog.updateFade(0, FRAME);

        assertEquals(1, fog.updateFade(0, 2 * FRAME), 1e-6);
    }

    @Test
    void longFramesMoveTheFadeOneCappedStep() {
        Fog fog = new Fog();
        fog.setEnabled(true);
        fog.updateFade(0, FRAME);

        assertEquals(0.92, fog.updateFade(0, 60_000_000_000L), 1e-6);
    }

    @Test
    void dimensionFilterLimitsTheFogToTheOverworldSky() {
        Fog fog = new Fog();

        assertTrue(fog.appliesTo(true));
        assertFalse(fog.appliesTo(false));
        set(fog, "Dimension Filter", "All");
        assertTrue(fog.appliesTo(false));
    }

    @SuppressWarnings("unchecked")
    private static <T> void set(Fog fog, String name, T value) {
        for (Setting<?> setting : fog.settings()) {
            if (setting.name().equals(name)) {
                ((Setting<T>) setting).set(value);
                return;
            }
        }
        throw new IllegalArgumentException("No setting " + name);
    }
}
