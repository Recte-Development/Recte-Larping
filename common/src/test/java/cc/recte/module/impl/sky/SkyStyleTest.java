package cc.recte.module.impl.sky;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SkyStyleTest {
    @Test
    void optionsNameTheSourceAndRoundTrip() {
        assertEquals("World: Israel Flag", SkyStyle.WORLD_ISRAEL_FLAG.option());
        assertEquals("Shader: Core Caustic", SkyStyle.CORE_CAUSTIC.option());
        for (SkyStyle style : SkyStyle.values()) {
            assertEquals(style, SkyStyle.byOption(style.option()));
        }
    }

    @Test
    void worldStylesAreMarkedClassic() {
        assertEquals("Ocean (Classic)", SkyStyle.WORLD_OCEAN.label());
        assertEquals("BlackHole", SkyStyle.BLACK_HOLE.label());
    }

    @Test
    void unknownOptionsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> SkyStyle.byOption("Shader: Rainbow"));
    }
}
