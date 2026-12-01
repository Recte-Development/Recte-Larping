package cc.recte.module.impl.cosmetic;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PetModelsTest {
    /** One second in: eyes open and the Dragon not breathing. */
    private static final double TIME = 1.0;

    @ParameterizedTest(name = "{0} {1} realism={2} glow={3}")
    @CsvSource({
            "DRAGON, GOLD, false, false, 4666",
            "DRAGON, SCALES, false, false, 6666",
            "DRAGON, GOLD, true, false, 6666",
            "DRAGON, GOLD, false, true, 994",
            "JELLYFISH, GLASS, false, false, 2160",
            "JELLYFISH, CRYSTAL, false, false, 1976",
            "JELLYFISH, GLASS, true, false, 2960",
            "JELLYFISH, GLASS, false, true, 712",
            "RUNE_ORB, GLASS, false, false, 1512",
            "RUNE_ORB, CRYSTAL, false, false, 1328",
            "RUNE_ORB, OBSIDIAN, false, false, 1318",
            "RUNE_ORB, GLASS, false, true, 112",
            "GHOST, WISP, false, false, 1992",
            "GHOST, WISP, false, true, 576",
            "BEE, MATTE, true, false, 2218",
            "BEE, MATTE, true, true, 200",
    })
    void drawsTheReferenceQuadCount(PetStyle style, PetFinish finish, boolean realism, boolean glowPass,
            int quads) {
        assertEquals(quads, count(style, finish, realism, glowPass, TIME));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"DRAGON, 4266", "JELLYFISH, 1760", "RUNE_ORB, 1112", "GHOST, 1592"})
    void blinkingDropsTheGlintsAndFlattensTheEyes(PetStyle style, int quads) {
        double blinking = Math.asin(0.999) / 0.8;
        assertEquals(quads, count(style, PetFinish.GOLD, false, false, blinking));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
            "SCALES, 0xFF638D7C", "OBSIDIAN, 0xFF1C1C2C", "GOLD, 0xFFEABF68", "ENERGY, 0xFFAE7FFF",
            "CRYSTAL, 0xFFAEE4EE", "WISP, 0xFFE0E8EB", "SILK, 0xFFC5B3DC", "GLASS, 0xFFB2DFED",
    })
    void naturalColoursAreTheFinishPaletteTinted(PetFinish finish, String expected) {
        assertEquals((int) Long.parseLong(expected.substring(2), 16), finish.tint(finish.natural()));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"GOLD, 0xFFF2DFBC", "OBSIDIAN, 0xFF5C5C64", "CRYSTAL, 0xFFE9EDEF", "SILK, 0xFFEAE8EC"})
    void theThemeAccentTakesTheFinishTint(PetFinish finish, String expected) {
        assertEquals((int) Long.parseLong(expected.substring(2), 16), finish.tint(0xFFEAEAEA));
    }

    private static int count(PetStyle style, PetFinish finish, boolean realism, boolean glowPass, double time) {
        int[] vertices = {0};
        PetShapes shapes = new PetShapes((x, y, z, u, v, argb) -> vertices[0]++, 0, 0, 0, new Affine(), 1,
                glowPass, realism ? PetFinish.MATTE : finish, 0, 0, 1);
        PetModels.draw(style, shapes, time, realism, finish, 0xFF808080, 0xFFE9B949, 0.3, 0, 0, 0, 0);
        assertEquals(0, vertices[0] % 4);
        return vertices[0] / 4;
    }
}
