package cc.recte.module.impl.camera;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class WaypointTest {
    @Test
    void namesLoseControlCharactersFormattingCodesAndOuterSpaces() {
        assertEquals("Base camp", Waypoint.cleanName("  Base\u0007 §camp\n "));
        assertEquals("", Waypoint.cleanName(null));
    }

    @Test
    void namesStopAtThirtyTwoCharactersWithoutSplittingAPair() {
        String face = new String(Character.toChars(0x1F600));
        String name = Waypoint.cleanName(repeat("a", 31) + face);

        assertEquals(repeat("a", 31), name);
        assertEquals(repeat("b", 32), Waypoint.cleanName(repeat("b", 40)));
    }

    @Test
    void colorsAreMadeOpaque() {
        assertEquals(0xFF123456, waypoint("Home", 0, 64, 0, 0x00123456).color());
    }

    @Test
    void invalidWaypointsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> waypoint(" ", 0, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> waypoint("Home ", 0, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> waypoint("Home", 30_000_001, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> waypoint("Home", 0, -4097, 0, 0));
        assertThrows(IllegalArgumentException.class,
                () -> new Waypoint(" ", "Home", 0, 0, 0, "minecraft:overworld", 0, true));
        assertThrows(IllegalArgumentException.class, () -> new Waypoint("id", "Home", 0, 0, 0, "", 0, true));
    }

    @Test
    void editingKeepsTheIdDimensionAndVisibility() {
        Waypoint hidden = waypoint("Home", 1, 2, 3, 0xFF000000).withVisible(false);
        Waypoint edited = hidden.edited("Mine", new Coordinates.BlockPos(4, 5, 6), 0xFFFFFFFF);

        assertEquals("id-Home", edited.id());
        assertEquals("Mine", edited.name());
        assertEquals(new Coordinates.BlockPos(4, 5, 6), edited.position());
        assertEquals("minecraft:overworld", edited.dimension());
        assertFalse(edited.visible());
    }

    @Test
    void defaultNamesCountOnPastTakenOnes() {
        assertEquals("Waypoint 1", Waypoint.defaultName(Collections.<Waypoint>emptyList()));
        assertEquals("Waypoint 3", Waypoint.defaultName(Arrays.asList(waypoint("Waypoint 2", 0, 0, 0, 0))));
        assertEquals("Waypoint 3", Waypoint.defaultName(Arrays.asList(waypoint("Home", 0, 0, 0, 0),
                waypoint("Waypoint 1", 0, 0, 0, 0))));
    }

    @Test
    void dimensionsReadAsTheirNames() {
        assertEquals("Overworld", Waypoint.dimensionLabel("minecraft:overworld"));
        assertEquals("Nether", Waypoint.dimensionLabel("minecraft:the_nether"));
        assertEquals("The End", Waypoint.dimensionLabel("minecraft:the_end"));
        assertEquals("Deep dark", Waypoint.dimensionLabel("somemod:deep_dark"));
        assertEquals("Twilight", Waypoint.dimensionLabel("twilight"));
        assertEquals("somemod:", Waypoint.dimensionLabel("somemod:"));
    }

    private static Waypoint waypoint(String name, int x, int y, int z, int color) {
        return new Waypoint("id-" + name, name, x, y, z, "minecraft:overworld", color, true);
    }

    private static String repeat(String text, int times) {
        StringBuilder repeated = new StringBuilder();
        for (int i = 0; i < times; i++) {
            repeated.append(text);
        }
        return repeated.toString();
    }
}
