package cc.recte.module.impl;

import cc.recte.module.impl.effect.TestWorld;
import cc.recte.setting.ColorSetting;
import org.junit.jupiter.api.Test;

import static cc.recte.module.impl.SettingValues.set;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldColorTest {
    private final WorldColor color = new WorldColor();

    @Test
    void defaultGradeChangesNothing() {
        float[] out = new float[16];

        color.gradeUniforms(out);

        assertArrayEquals(new float[]{1, 1, 0, 1, 1, 1, 1, 0, 1, 1, 1, 0, 1, 1, 1, 0}, out);
    }

    @Test
    void gradeFollowsTheSettings() {
        set(color, "Saturation", 1.5);
        set(color, "Contrast", 0.75);
        set(color, "Exposure", -1.0);
        set(color, "Gamma", 2.0);
        set(color, "Vignette", 0.25);
        TestWorld.<ColorSetting>setting(color, "Tint").set(0xFF336699);
        TestWorld.<ColorSetting>setting(color, "Shadow Tint").set(0xFF000080);
        TestWorld.<ColorSetting>setting(color, "Highlight Tint").set(0xFFFF0000);
        float[] out = new float[16];

        color.gradeUniforms(out);

        assertArrayEquals(new float[]{1.5f, 0.75f, -1, 2,
                0x33 / 255f, 0x66 / 255f, 0x99 / 255f, 0.25f,
                0, 0, 0x80 / 255f, 0,
                1, 0, 0, 0}, out, 1e-6f);
    }

    @Test
    void lightingStaysNativeWithoutAmbientStrength() {
        float[] tint = {9, 9, 9};

        assertFalse(color.lightTint(tint));
        assertArrayEquals(new float[]{1, 1, 1}, tint);
    }

    @Test
    void whiteAmbientColorKeepsNativeLighting() {
        set(color, "Ambient Strength", 1.0);
        TestWorld.<ColorSetting>setting(color, "Ambient Color").set(0x80FFFFFF);
        float[] tint = new float[3];

        assertFalse(color.lightTint(tint));
        assertArrayEquals(new float[]{1, 1, 1}, tint);
    }

    @Test
    void ambientStrengthMovesTheLightTowardTheColor() {
        float[] tint = new float[3];
        set(color, "Ambient Strength", 1.0);

        assertTrue(color.lightTint(tint));
        assertArrayEquals(new float[]{0xAE / 255f, 0x79 / 255f, 1}, tint, 1e-6f);

        set(color, "Ambient Strength", 0.5);
        color.lightTint(tint);
        assertArrayEquals(new float[]{(1 + 0xAE / 255f) / 2, (1 + 0x79 / 255f) / 2, 1}, tint, 1e-6f);
    }

    @Test
    void ambientColorShowsOnlyWithSomeStrength() {
        ColorSetting ambient = TestWorld.setting(color, "Ambient Color");

        assertFalse(ambient.isVisible());
        set(color, "Ambient Strength", 0.05);
        assertTrue(ambient.isVisible());
    }

    @Test
    void statusReportsAGradeProblemWhileEnabled() {
        color.setGradeProblem(WorldColor.NO_SHADERS);
        assertEquals("", color.status());

        color.setEnabled(true);
        assertEquals(WorldColor.NO_SHADERS, color.status());
        color.setGradeProblem("");
        assertEquals("", color.status());
    }
}
