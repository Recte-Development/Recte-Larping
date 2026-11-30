package cc.recte.module.impl;

import cc.recte.module.impl.chams.ColorBuffer;
import cc.recte.setting.ColorSetting;
import cc.recte.setting.Setting;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

import static cc.recte.module.impl.SettingValues.set;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CrystalChamsTest {
    private final CrystalChams chams = new CrystalChams();

    @ParameterizedTest
    @ValueSource(strings = {"Gem", "Orb", "Prism"})
    void everyModelDrawsAroundTheCrystalCenter(String model) {
        set(chams, "Model", model);
        set(chams, "Bounce", 0);
        ColorBuffer quads = draw(false, false);

        assertTrue(quads.vertexCount() > 0 && quads.vertexCount() % 4 == 0);
        for (int i = 0; i < quads.vertexCount(); i++) {
            // The center floats 1.2 blocks above the foot; nothing reaches further than the outer ring.
            float dx = quads.x(i);
            float dy = quads.y(i) - 1.2f;
            float dz = quads.z(i);
            assertTrue(Math.sqrt(dx * dx + dy * dy + dz * dz) < 0.75, model + " vertex " + i);
        }
    }

    @Test
    void theBaseAddsAPlateAndARing() {
        set(chams, "Model", "Gem");
        int without = draw(false, false).vertexCount();
        int with = draw(true, false).vertexCount();

        assertEquals((6 + 48) * 4, with - without);

        set(chams, "Base", "Never");
        assertEquals(without, draw(true, false).vertexCount());
        assertEquals(Boolean.FALSE, chams.showsBase());
    }

    @Test
    void theGlowPassDrawsOnlyCoresAndRingsAndNothingWithoutGlow() {
        set(chams, "Model", "Prism");
        int full = draw(false, false).vertexCount();
        int glow = draw(false, true).vertexCount();
        assertTrue(glow > 0 && glow < full);

        set(chams, "Glow", false);
        assertEquals(0, draw(false, true).vertexCount());
    }

    @Test
    void tintCarriesTheOpacity() {
        set(chams, "Color mode", "Custom");
        color("Color").set(0xFF102030);
        set(chams, "Opacity", 50);

        assertEquals(0x7F102030, chams.tint(3, 4));
        assertTrue(chams.translucent());
        assertTrue(chams.recolorsVanilla());
    }

    @Test
    void originalColorsWithoutGlowLeaveTheVanillaModelAlone() {
        set(chams, "Color mode", "Original");
        set(chams, "Glow", false);

        assertFalse(chams.recolorsVanilla());
        assertNull(chams.showsBase());
        assertEquals(1, chams.scale(), 1e-6f);
    }

    private ColorBuffer draw(boolean showsBottom, boolean glowPass) {
        ColorBuffer quads = new ColorBuffer();
        chams.drawModel(quads, 0, 0, 0, 0, 0, 0, 0, showsBottom, glowPass);
        return quads;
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
