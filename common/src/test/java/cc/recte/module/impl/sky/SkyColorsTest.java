package cc.recte.module.impl.sky;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SkyColorsTest {
    @Test
    void adjustKeepsAColorAtFullSaturationAndBrightness() {
        assertEquals(0xFF171025, SkyColors.adjust(0xFF171025, 1, 1));
    }

    @Test
    void adjustTurnsGreyAtZeroSaturation() {
        assertEquals(0xFF131313, SkyColors.adjust(0xFF171025, 0, 1));
    }

    @Test
    void adjustClampsBrightChannels() {
        assertEquals(0xFFFFFFFF, SkyColors.adjust(0xFF808080, 1, 3));
    }

    @Test
    void adjustDropsAlpha() {
        assertEquals(0xFF070411, SkyColors.adjust(0x00080413, 0.9f, 1));
    }

    // Expected colors from an independent rendition of the reference's horizon formulas.
    @ParameterizedTest
    @CsvSource({
            "WATER, FFEAEAEA, 0.01, FF2F2F2F",
            "CAUSTIC, FFFF4020, 0.02, FF401008",
            "NEBULA, FFFF4020, 0.02, FFFF4623",
            "AURORA, FFEAEAEA, 0.01, FF0F1119",
            "STARFALL, FFFF4020, 0.02, FF0B060B",
            "BLACK_HOLE, FFFF4020, 0.02, FF020203",
            "PLASMA, FFEAEAEA, 0.01, FF989898",
            "VORONOI, FFFF4020, 0.02, FF992613",
            "CORE_CAUSTIC, FFEAEAEA, 0.01, FF626262",
            "CORE_NEBULA, FFFF4020, 0.02, FFB1523E",
            "SUNSET, FFEAEAEA, 0.01, FFD7A156",
            "THUNDERSTORM, FFFF4020, 0.02, FF151316",
            "CHRISTMAS, FFEAEAEA, 0.01, FF3B2D53",
            "VOLCANO, FFEAEAEA, 0.01, FF1C0904",
            "SANDSTORM, FFEAEAEA, 0.01, FF81582C",
            "SANDSTORM, FFFF4020, 0.02, FFA54725",
    })
    void shaderHorizonFollowsEachProgram(SkyStyle style, String tint, float intensity, String expected) {
        int argb = (int) Long.parseLong(tint, 16);

        assertEquals((int) Long.parseLong(expected, 16), SkyColors.shaderHorizon(style, argb, intensity));
    }
}
