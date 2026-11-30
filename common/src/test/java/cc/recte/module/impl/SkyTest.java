package cc.recte.module.impl;

import cc.recte.module.impl.sky.SkyLayout;
import cc.recte.module.impl.sky.SkyStyle;
import cc.recte.module.impl.sky.StubSkySupport;
import cc.recte.setting.Setting;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static cc.recte.module.impl.SettingValues.set;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SkyTest {
    private static final long FRAME = 50_000_000L;

    private final float[] out = new float[SkyLayout.MAX_FLOATS];

    @AfterEach
    void clearStub() {
        StubSkySupport.reason = null;
    }

    @Test
    void defaultsToTheNebulaWorldSky() {
        Sky sky = new Sky();

        assertEquals(SkyStyle.WORLD_NEBULA, sky.style());
        assertTrue(sky.tintsFog());
        assertEquals(0xFF161023, sky.fogColor());
    }

    @Test
    void nebulaPaletteCarriesItsSettings() {
        Sky sky = new Sky();

        sky.palette(out, 0, 0, 0, 0, 0);

        assertEquals(0x07 / 255f, out[0], 1e-6);
        assertEquals(0x04 / 255f, out[1], 1e-6);
        assertEquals(0x11 / 255f, out[2], 1e-6);
        assertEquals(1, out[3]);
        assertEquals(0x16 / 255f, out[4], 1e-6);
        assertEquals(0.65f, out[10], 1e-6);
        assertEquals(1, out[12], 1e-6);
        assertEquals(0.9f, out[13], 1e-6);
        assertEquals(0.85f, out[14], 1e-6);
        assertEquals(0.45f, out[15], 1e-6);
        assertEquals(1, out[20]);
        assertEquals(0.35f, out[21], 1e-6);
        assertEquals(1, out[22]);
        assertEquals(1, out[24]);
    }

    @Test
    void starsOffDarkensOnlyTheNebulaStarField() {
        Sky sky = new Sky();
        set(sky, "Stars", false);

        sky.palette(out, 0, 0, 0, 0, 0);

        assertEquals(0, out[10]);
    }

    @Test
    void animationAdvancesByUnpausedFrameTimeAndHoldsWhilePaused() {
        Sky sky = new Sky();
        set(sky, "Nebula Animation Speed", 2.0);
        sky.beginFrame(FRAME, false);
        sky.palette(out, 0, 0, 0, 0, 0);
        assertEquals(0, out[16], "the first frame does not move");

        sky.beginFrame(2 * FRAME, false);
        sky.palette(out, 0, 0, 0, 0, 0);
        assertEquals(0.1f, out[16], 1e-6);

        sky.beginFrame(3 * FRAME, true);
        sky.palette(out, 0, 0, 0, 0, 0);
        assertEquals(0.1f, out[16], 1e-6);
    }

    @Test
    void aLongFrameMovesTheSkyAtMostATenthOfASecond() {
        Sky sky = new Sky();
        sky.beginFrame(FRAME, false);
        sky.palette(out, 0, 0, 0, 0, 0);

        sky.beginFrame(FRAME + 5_000_000_000L, false);
        sky.palette(out, 0, 0, 0, 0, 0);

        assertEquals(0.1f, out[16], 1e-6);
    }

    @Test
    void rotationFollowsDegreesPerSecond() {
        Sky sky = new Sky();
        set(sky, "Style", SkyStyle.WORLD_ISRAEL_FLAG.option());
        set(sky, "Rotation Speed", -0.2);
        sky.beginFrame(FRAME, false);
        sky.palette(out, 0, 0, 0, 0, 0);

        sky.beginFrame(FRAME * 3, false);
        sky.palette(out, 0, 0, 0, 0, 0);

        assertEquals((float) Math.toRadians(-0.2 * 0.1), out[0], 1e-9);
        assertEquals(1, out[1]);
        assertEquals(1, out[2]);
    }

    @Test
    void switchingStylesStartsTheNewOneWithoutAJump() {
        Sky sky = new Sky();
        set(sky, "Style", SkyStyle.AURORA.option());
        sky.beginFrame(FRAME, false);
        sky.palette(out, 0, 0, 0, 0, 0);
        sky.beginFrame(2 * FRAME, false);
        sky.palette(out, 0, 0, 0, 0, 0);
        assertEquals(0.05f * 1.2f, out[0], 1e-6);

        set(sky, "Style", SkyStyle.PLASMA.option());
        sky.beginFrame(3 * FRAME, false);
        sky.palette(out, 0, 0, 0, 0, 0);

        assertEquals(0, out[0]);
    }

    @Test
    void oceanPaletteUsesItsColorsAndQuality() {
        Sky sky = new Sky();
        set(sky, "Style", SkyStyle.WORLD_OCEAN.option());
        set(sky, "Sky Quality", "Ultra");
        set(sky, "Horizon Blend", false);

        sky.palette(out, 0, 0, 0, 0, 0);

        assertEquals(0x02 / 255f, out[0], 1e-6);
        assertEquals(0x4F / 255f, out[6], 1e-6);
        assertEquals(1, out[10]);
        assertEquals(0, out[11]);
        assertEquals(3, out[15]);
        assertEquals(0x46 / 255f, out[20], 1e-6);
        assertEquals(5, out[24]);
        assertEquals(0.65f, out[25], 1e-6);
        assertEquals(0.8f, out[26], 1e-6);
        assertEquals(0xFF022B4F, sky.fogColor());
    }

    @Test
    void shaderPaletteCarriesTheViewAndTint() {
        Sky sky = new Sky();
        set(sky, "Style", SkyStyle.WATER.option());
        set(sky, "Alpha", 0.5);

        sky.palette(out, 1920, 1080, 1.5f, -0.25f, 70);

        assertEquals(1920, out[1]);
        assertEquals(1080, out[2]);
        assertEquals(0xEA / 255f, out[4], 1e-6);
        assertEquals(0.5f, out[7], 1e-6);
        assertEquals(1, out[8]);
        assertEquals(5, out[9]);
        assertEquals(0.01f, out[10], 1e-6);
        assertEquals(1.5f, out[12]);
        assertEquals(-0.25f, out[13]);
        assertEquals(70, out[14]);
    }

    @Test
    void coreShaderStylesStayOpaque() {
        Sky sky = new Sky();
        set(sky, "Style", SkyStyle.SUNSET.option());
        set(sky, "Alpha", 0.3);
        set(sky, "Theme Color", false);
        setColor(sky, "Custom Color", 0xFF102030);

        sky.palette(out, 1, 1, 0, 0, 0);

        assertEquals(1, out[7]);
        assertEquals(0x10 / 255f, out[4], 1e-6);
    }

    @Test
    void shaderSkiesAlwaysTintTheFogButWorldSkiesFollowMatchFog() {
        Sky sky = new Sky();
        set(sky, "Match Fog", false);
        assertFalse(sky.tintsFog());

        set(sky, "Style", SkyStyle.VOLCANO.option());

        assertTrue(sky.tintsFog());
        assertEquals(0xFF1C0904, sky.fogColor());
    }

    @Test
    void statusExplainsUnavailableShadersAndFailedStyles() {
        Sky sky = new Sky();
        assertEquals("", sky.status());

        sky.markFailed(SkyStyle.WORLD_NEBULA, "test");
        assertFalse(sky.canDraw());
        assertEquals("Nebula (Classic) failed to load; showing the vanilla sky", sky.status());

        StubSkySupport.reason = "Shaders are unavailable";
        assertEquals("Shaders are unavailable", sky.status());

        StubSkySupport.reason = null;
        sky.setEnabled(true);
        assertTrue(sky.canDraw());
        assertEquals("", sky.status());
    }

    @Test
    void settingsShowForTheSelectedSkyOnly() {
        Sky sky = new Sky();
        assertTrue(visible(sky, "Nebula Brightness"));
        assertTrue(visible(sky, "Star Density"));
        assertFalse(visible(sky, "Exposure"));
        assertFalse(visible(sky, "Speed"));

        set(sky, "Stars", false);
        assertFalse(visible(sky, "Star Brightness"));
        assertFalse(visible(sky, "Star Density"));

        set(sky, "Style", SkyStyle.WORLD_ISRAEL_FLAG.option());
        assertTrue(visible(sky, "Exposure"));
        assertTrue(visible(sky, "Fog Distance"));
        assertFalse(visible(sky, "Caustic Scale"));
        assertFalse(visible(sky, "Stars"));

        set(sky, "Style", SkyStyle.BLACK_HOLE.option());
        assertTrue(visible(sky, "Intensity"));
        assertFalse(visible(sky, "Scale"));
        assertFalse(visible(sky, "Fog Distance"));
        assertFalse(visible(sky, "Lightning Rate"));

        set(sky, "Style", SkyStyle.THUNDERSTORM.option());
        assertFalse(visible(sky, "Intensity"));
        assertFalse(visible(sky, "Alpha"));
        assertTrue(visible(sky, "Lightning Rate"));
    }

    private static boolean visible(Sky sky, String name) {
        return find(sky, name).isVisible();
    }

    @SuppressWarnings("unchecked")
    private static void setColor(Sky sky, String name, int argb) {
        ((Setting<Integer>) find(sky, name)).set(argb);
    }

    private static Setting<?> find(Sky sky, String name) {
        for (Setting<?> setting : sky.settings()) {
            if (setting.name().equals(name)) {
                return setting;
            }
        }
        throw new IllegalArgumentException("No setting " + name);
    }
}
