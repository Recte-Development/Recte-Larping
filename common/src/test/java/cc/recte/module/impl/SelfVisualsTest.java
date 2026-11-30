package cc.recte.module.impl;

import cc.recte.module.impl.chams.SelfMaterial;
import cc.recte.module.impl.chams.SpriteBuffer;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.Setting;
import cc.recte.theme.Theme;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static cc.recte.module.impl.SettingValues.set;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SelfVisualsTest {
    private static final float[] RIGHT = {1, 0, 0};
    private static final float[] UP = {0, 1, 0};

    private final SelfVisuals visuals = new SelfVisuals();
    private final Object world = new Object();
    private final Object player = new Object();

    @ParameterizedTest
    @CsvSource({"Downward, 0.0875, 0", "Upward, -0.0875, 0", "Horizontal, 0.0875, 1", "Static, 0, 0"})
    void rainbowPhaseFollowsTheDirection(String direction, float phase, float horizontal) {
        set(visuals, "Direction", direction);
        set(visuals, "Rainbow Speed", 0.5);
        tick(3);

        float[] block = visuals.materialParameters(new float[16], SelfMaterial.RAINBOW, 0.4f, 0.5f);

        assertEquals(phase, block[8], 1e-6f, "3.5 ticks are 0.175 s at half a cycle per second");
        assertEquals(horizontal, block[10]);
        assertEquals(0.5f, block[9], 1e-6f, "default Gradient Scale");
        assertEquals(0.62f, block[0], 1e-6f, "saturation");
        assertEquals(0.95f, block[1], 1e-6f, "brightness");
        assertEquals(0.4f, block[3], 1e-6f, "pass alpha");
    }

    @Test
    void rainbowPhaseWrapsEveryCycle() {
        set(visuals, "Rainbow Speed", 2);
        tick(30);

        assertEquals(0, visuals.materialParameters(new float[16], SelfMaterial.RAINBOW, 1, 0)[8], 1e-6f,
                "1.5 s at 2 cycles per second is 3 cycles");
    }

    @Test
    void chamsTakeTheirColorsPatternAndPhase() {
        set(visuals, "Style", "Camo");
        set(visuals, "Pattern Speed", 1);
        set(visuals, "Pattern Scale", 2);
        set(visuals, "Shading", 0.25);
        tick(30);

        float[] block = visuals.materialParameters(new float[16], visuals.material(), 0.5f, 0);

        assertEquals(1, block[0], 1e-6f);
        assertEquals(0xC2 / 255f, block[1], 1e-6f);
        assertEquals(0x3A / 255f, block[2], 1e-6f);
        assertEquals(0.5f, block[3], 1e-6f, "the primary color's alpha times the pass alpha");
        assertEquals(0x2A / 255f, block[4], 1e-6f);
        assertEquals(0.25f, block[7], 1e-6f);
        assertEquals(0.5f, block[8], 1e-6f, "1.5 s at one cycle per second");
        assertEquals(2, block[11], 1e-6f);

        set(visuals, "Theme Palette", true);
        block = visuals.materialParameters(block, visuals.material(), 1, 0);
        assertEquals((Theme.ACCENT >> 16 & 0xFF) / 255f, block[0], 1e-6f);
        assertEquals((Theme.ACCENT_SECONDARY >> 16 & 0xFF) / 255f, block[4], 1e-6f);
    }

    @Test
    void glassFlowsOnceAroundEveryTwoPiSeconds() {
        set(visuals, "Style", "Liquid Glass");
        set(visuals, "Surface Flow", 1);
        tick(140);

        float[] block = visuals.materialParameters(new float[16], SelfMaterial.LIQUID_GLASS, 0.62f, 0);

        assertEquals(7 - 2 * Math.PI, block[8], 1e-5f);
        assertEquals(0.78f, block[0], 1e-6f);
        assertEquals(0.8f, block[1], 1e-6f);
        assertEquals(0.18f, block[2], 1e-6f);
        assertEquals(0x87 / 255f, block[12], 1e-6f, "the default environment color");
    }

    @Test
    void stylesChooseTheirMaterialAndPasses() {
        assertEquals(SelfMaterial.RAINBOW, visuals.material());
        assertTrue(visuals.drawsOutline());

        set(visuals, "Style", "Outline");
        assertNull(visuals.material());
        assertTrue(visuals.drawsOutline());
        assertFalse(visuals.modelBloom());

        set(visuals, "Style", "Comets");
        assertNull(visuals.material());
        assertFalse(visuals.drawsOutline());

        set(visuals, "Style", "Liquid Glass");
        set(visuals, "Affect Held Items", true);
        set(visuals, "Model Bloom", true);
        assertFalse(visuals.stylesHeldItems(), "glass never styles held items");
        assertEquals(0.62f, visuals.opacity(), 1e-6f);
        assertEquals(SelfMaterial.GLASS_GLOW, visuals.bloomMaterial());
        assertEquals(0.62f * 0.25f, visuals.bloomAlpha(), 1e-6f);
        assertTrue(visuals.refracts());
        set(visuals, "Refraction Strength", 0);
        assertFalse(visuals.refracts());

        set(visuals, "Style", "Ghost");
        set(visuals, "Model Opacity", 0.5);
        assertTrue(visuals.stylesHeldItems());
        assertEquals(0.5f, visuals.opacity(), 1e-6f);
        assertEquals(0.25f, visuals.bloomAlpha(), 1e-6f);
        assertFalse(visuals.stylesCape(), "only Rainbow Outline styles the cape");
    }

    @Test
    void readsTheOldNameOfRainbowOutline() {
        set(visuals, "Style", "Ghost");
        set(visuals, "Style", "Theme Gradient");

        assertEquals(SelfMaterial.RAINBOW, visuals.material());
    }

    @Test
    void showsOnlyTheSettingsOfTheStyle() {
        assertTrue(visible("Rainbow Speed"));
        set(visuals, "Direction", "Static");
        assertFalse(visible("Rainbow Speed"));
        assertTrue(visible("Gradient Scale"));
        assertFalse(visible("Primary Color"));

        set(visuals, "Style", "Metallic");
        assertTrue(visible("Secondary Color"));
        assertTrue(visible("Shading"));
        assertFalse(visible("Pattern Scale"));
        assertFalse(visible("Affect Cape"));

        set(visuals, "Style", "Glow");
        assertFalse(visible("Secondary Color"));
        assertFalse(visible("Shading"));

        set(visuals, "Style", "Liquid Glass");
        assertFalse(visible("Model Opacity"));
        assertTrue(visible("Refraction Strength"));
        set(visuals, "Enhanced Refraction", false);
        assertFalse(visible("Refraction Strength"));

        set(visuals, "Style", "Outline");
        assertTrue(visible("Outline Thickness"));
        assertFalse(visible("Model Bloom"));
        set(visuals, "Outline", false);
        assertFalse(visible("Outline Thickness"));

        set(visuals, "Style", "Comets");
        assertFalse(visible("Outline"));
        assertTrue(visible("Trail Length"));
        assertFalse(visible("Comet Color"));
        set(visuals, "Theme Colors", false);
        assertTrue(visible("Comet Color"));
    }

    @Test
    void haloUsesTheOutlineOpacityRatherThanTheColorsAlpha() {
        float[] block = visuals.haloParameters(new float[8], 200, 100);

        assertEquals(0.7f, block[3], 1e-6f);
        assertEquals(1.5f, block[4], 1e-6f);
        assertEquals(0, block[5]);
        assertEquals(0.005f, block[6], 1e-6f);
        assertEquals(0.01f, block[7], 1e-6f);

        set(visuals, "Outline Bloom", true);
        assertEquals(0.2f, visuals.haloParameters(block, 200, 100)[5], 1e-6f);
    }

    @Test
    void refractionShiftsAtMostTheStrengthInPixels() {
        set(visuals, "Refraction Strength", 4);

        float[] block = visuals.refractionParameters(new float[4], 400, 200);

        assertEquals(0.01f, block[0], 1e-6f);
        assertEquals(0.02f, block[1], 1e-6f);
    }

    @Test
    void cometsOrbitOutsideTheBody() {
        comets();
        set(visuals, "Orbit Radius", 0.3);

        visuals.updateComets(true, world, player, 10, 64, 10, 10, 64, 10, 1.8, 0.6, 0);
        float[] disc = disc(draw(), 0);

        assertEquals(0.6 * 0.71 + 0.055, disc[0] - 10, 1e-5, "comet 0 starts on +x, outside the body");
        assertEquals(0, disc[2] - 10, 1e-5);
        double margin = 0.055 * 3.2;
        assertEquals(64 + margin + 0.5 * (1.8 - 2 * margin), disc[1], 1e-5, "halfway up its band");
    }

    @Test
    void cometsAreSmallerOnASmallBody() {
        comets();

        visuals.updateComets(true, world, player, 0, 0, 0, 0, 0, 0, 0.32, 0.6, 0);
        float[] disc = disc(draw(), 0);

        assertEquals(0.04, disc[3], 1e-6, "a body 0.32 tall holds comets of an eighth of that");
    }

    @Test
    void cometsFadeInAndStartOverAfterATeleport() {
        comets();
        visuals.updateComets(true, world, player, 0, 64, 0, 0, 64, 0, 1.8, 0.6, 0);
        assertEquals(0, discAlpha(draw(), 0), "just started");

        tick(3);
        visuals.updateComets(true, world, player, 1, 64, 0, 1, 64, 0, 1.8, 0.6, 0);
        assertEquals((int) (0.9 * 255), discAlpha(draw(), 0), "faded in after 0.15 s");

        tick(1);
        visuals.updateComets(true, world, player, 20, 64, 0, 20, 64, 0, 1.8, 0.6, 0);
        assertEquals(0, discAlpha(draw(), 0), "a jump of 19 blocks restarts the fade");

        visuals.updateComets(false, world, player, 20, 64, 0, 20, 64, 0, 1.8, 0.6, 0);
        assertFalse(visuals.showsComets());
        assertEquals(0, draw().vertexCount());
    }

    @Test
    void cometsAnchorWhereThePlayerIsDrawnUnlessThatIsFarAway() {
        comets();
        visuals.updateComets(true, world, player, 0, 64, 0, 0.5, 64, 0, 1.8, 0.6, 0);
        assertEquals(0.5 + 0.52, disc(draw(), 0)[0], 1e-5);

        visuals.updateComets(true, world, player, 0, 64, 0, 30, 64, 0, 1.8, 0.6, 0);
        assertEquals(0.52, disc(draw(), 0)[0], 1e-5);
    }

    @Test
    void aStyleChangeDropsTheComets() {
        comets();
        visuals.updateComets(true, world, player, 0, 64, 0, 0, 64, 0, 1.8, 0.6, 0);
        assertTrue(visuals.showsComets());

        set(visuals, "Style", "Ghost");
        assertFalse(visuals.showsComets());
    }

    private void comets() {
        visuals.setEnabled(true);
        set(visuals, "Style", "Comets");
    }

    private void tick(int count) {
        for (int i = 0; i < count; i++) {
            visuals.onTick();
        }
    }

    private boolean visible(String name) {
        for (Setting<?> setting : visuals.settings()) {
            if (setting.name().equals(name)) {
                return setting.isVisible();
            }
        }
        throw new IllegalArgumentException(name);
    }

    private SpriteBuffer draw() {
        SpriteBuffer quads = new SpriteBuffer();
        visuals.drawComets(quads, 0, 0, 0, 0, 64, 5, RIGHT, UP);
        return quads;
    }

    /**
     * The center and half size of a comet's solid disc: each comet ends with its halo, disc and center sprites, and
     * the comets follow one another.
     */
    private static float[] disc(SpriteBuffer quads, int comet) {
        int first = discVertex(quads, comet);
        float[] v = quads.vertices();
        float x = 0;
        float y = 0;
        float z = 0;
        for (int i = first; i < first + 4; i++) {
            x += v[i * 5] / 4;
            y += v[i * 5 + 1] / 4;
            z += v[i * 5 + 2] / 4;
        }
        return new float[] {x, y, z, x - v[first * 5]};
    }

    private static int discAlpha(SpriteBuffer quads, int comet) {
        return quads.color(discVertex(quads, comet)) >>> 24;
    }

    private static int discVertex(SpriteBuffer quads, int comet) {
        return quads.vertexCount() / 3 * (comet + 1) - 8;
    }

    @Test
    void styleOptionsMatchTheMaterials() {
        ModeSetting style = null;
        for (Setting<?> setting : visuals.settings()) {
            if (setting.name().equals("Style")) {
                style = (ModeSetting) setting;
            }
        }
        for (String option : style.options()) {
            style.set(option);
            assertEquals(!option.equals("Comets") && !option.equals("Outline"), visuals.material() != null, option);
        }
    }
}
