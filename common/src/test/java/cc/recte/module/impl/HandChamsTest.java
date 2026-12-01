package cc.recte.module.impl;

import cc.recte.setting.ColorSetting;
import cc.recte.setting.Setting;
import org.junit.jupiter.api.Test;

import static cc.recte.module.impl.SettingValues.set;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HandChamsTest {
    private final HandChams chams = new HandChams();

    @Test
    void packsTheParameterBlockInShaderOrder() {
        set(chams, "Line Width", 3);
        set(chams, "Gradient Scale", 2);
        set(chams, "Fill Opacity", 0.5);
        set(chams, "Outline Opacity", 0.75);
        set(chams, "Glow Radius", 10);
        set(chams, "Glow Intensity", 0.6);
        color("Color 1").set(0x80FF0000);
        color("Color 2").set(0xFF0000FF);

        float[] block = chams.parameters(new float[24], 800, 400, 1, 0);

        assertArrayEquals(new float[] {
                3, 2, 0.5f, 0.75f,
                0, 0, 10, 0.6f,
                1, 0, 0, 128 / 255f,
                0, 0, 1, 1,
                1, 0, 0, 0,
                1 / 800f, 1 / 400f, 0, 0}, block, 1e-6f);
    }

    @Test
    void gradientPhaseAdvancesBySpeedAndWraps() {
        set(chams, "Speed", 0.5);
        chams.advance(0);
        chams.advance(3_000_000_000L);
        assertEquals(0.5f, phase(), 1e-6f);

        // A clock that steps back leaves the phase where it was.
        chams.advance(1_000_000_000L);
        assertEquals(0.5f, phase(), 1e-6f);

        set(chams, "Speed", 0);
        chams.advance(9_000_000_000L);
        assertEquals(0.5f, phase(), 1e-6f);
    }

    @Test
    void disablingRestartsTheGradient() {
        chams.setEnabled(true);
        chams.advance(0);
        chams.advance(500_000_000L);
        assertEquals(0.25f, phase(), 1e-6f);

        chams.setEnabled(false);
        chams.advance(2_000_000_000L);
        assertEquals(0, phase(), 1e-6f);
    }

    @Test
    void glowsOnlyWithBothARadiusAndAnIntensity() {
        assertTrue(chams.glows());
        set(chams, "Glow Intensity", 0);
        assertFalse(chams.glows());
        assertEquals(0, chams.parameters(new float[24], 1, 1, 0, 0)[7]);

        set(chams, "Glow Intensity", 0.5);
        set(chams, "Glow Radius", 0);
        assertFalse(chams.glows());
        assertEquals(0, chams.parameters(new float[24], 1, 1, 0, 0)[7]);
    }

    private float phase() {
        return chams.parameters(new float[24], 1, 1, 0, 0)[5];
    }

    private ColorSetting color(String name) {
        for (Setting<?> setting : chams.settings()) {
            if (setting.name().equals(name)) {
                return (ColorSetting) setting;
            }
        }
        throw new IllegalArgumentException(name);
    }
}
