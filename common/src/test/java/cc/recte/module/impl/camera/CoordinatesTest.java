package cc.recte.module.impl.camera;

import cc.recte.module.impl.camera.Coordinates.BlockPos;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CoordinatesTest {
    private static final BlockPos PLAYER = new BlockPos(100, 64, -20);

    @ParameterizedTest
    @ValueSource(strings = {"1 2 3", "1, 2, 3", "1;2;3", "  (1 2 3)  ", "[1,2,3]", "1.9 2.2 3.99", "+1 2 3"})
    void readsThreeCoordinatesInTheWaysPlayersWriteThem(String text) {
        assertEquals(new BlockPos(1, 2, 3), Coordinates.parse(text, PLAYER));
    }

    @Test
    void twoCoordinatesAreXAndZAtTheGivenHeight() {
        assertEquals(new BlockPos(5, 64, 7), Coordinates.parse("5 7", PLAYER));
    }

    @Test
    void blankTextIsTheGivenPosition() {
        assertEquals(PLAYER, Coordinates.parse("  ", PLAYER));
        assertEquals(PLAYER, Coordinates.parse(null, PLAYER));
    }

    @Test
    void tildesCountFromTheGivenPosition() {
        assertEquals(new BlockPos(100, 69, -23), Coordinates.parse("~ ~5 ~-3", PLAYER));
        assertEquals(new BlockPos(100, 64, -19), Coordinates.parse("~0.5 ~ ~1.5", PLAYER));
    }

    @Test
    void decimalsRoundDownToTheirBlock() {
        assertEquals(new BlockPos(-1, 0, 0), Coordinates.parse("-0.5 .5 0", PLAYER));
    }

    @ParameterizedTest
    @ValueSource(strings = {"1", "1 2 3 4", "a b c", "1 2 x", "~~1 2 3", "1e3 2 3", "- 2 3"})
    void otherTextAsksForTheFormat(String text) {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> Coordinates.parse(text, PLAYER));
        assertEquals(Coordinates.FORMAT_HINT, error.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {"30000001 0 0", "0 4097 0", "0 0 -30000001", "~29999950 0 0"})
    void positionsPastTheWorldLimitsAreRejected(String text) {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> Coordinates.parse(text, PLAYER));
        assertEquals("Those coordinates are outside the world", error.getMessage());
    }

    @Test
    void distancesShowInMetersThenKilometers() {
        assertEquals("0m", Coordinates.formatDistance(0.4));
        assertEquals("12m", Coordinates.formatDistance(12.4));
        assertEquals("999m", Coordinates.formatDistance(999.4));
        assertEquals("1.0km", Coordinates.formatDistance(999.5));
        assertEquals("2.3km", Coordinates.formatDistance(2349));
    }

    @Test
    void pointsPastSixtyFourBlocksScaleBackToIt() {
        assertEquals(1, Coordinates.distanceScale(64));
        assertEquals(0.5, Coordinates.distanceScale(128));
    }

    @Test
    void aLabelClearOfOthersStaysWhereItIs() {
        List<float[]> placed = new ArrayList<float[]>();
        assertEquals(50, Coordinates.placeLabel(placed, 10, 50, 5, 5));
        assertEquals(50, Coordinates.placeLabel(placed, 30, 50, 5, 5));

        assertEquals(2, placed.size());
        assertArrayEquals(new float[] {25, 45, 35, 55}, placed.get(1));
    }

    @Test
    void overlappingLabelsStackUpwardWithAGap() {
        List<float[]> placed = new ArrayList<float[]>();
        Coordinates.placeLabel(placed, 10, 50, 5, 5);

        assertEquals(38, Coordinates.placeLabel(placed, 12, 52, 5, 5));
        assertEquals(26, Coordinates.placeLabel(placed, 8, 50, 5, 5));
    }
}
