package cc.recte.gui.menu;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AsciiIntroTest {
    /** A 180 by 180 mask with a filled square from (80, 80) to (89, 89). */
    private static List<String> squareMask() {
        List<String> lines = new ArrayList<String>();
        for (int y = 0; y < 180; y++) {
            StringBuilder line = new StringBuilder();
            for (int x = 0; x < 180; x++) {
                line.append(x >= 80 && x < 90 && y >= 80 && y < 90 ? '1' : '0');
            }
            lines.add(line.toString());
        }
        return lines;
    }

    @Test
    void sampledPixelsGiveAFrontAndBackPointAndEdgesGiveFiveWallPoints() {
        float[] cloud = AsciiIntro.pointCloud(AsciiIntro.parseMask(squareMask()));

        // Pixels 80, 82 ... 88 on each axis are sampled; the 9 on the square's left or top edge get walls.
        assertEquals((25 * 2 + 9 * 5) * 6, cloud.length);
    }

    @Test
    void rejectsMasksOfTheWrongSize() {
        List<String> shortMask = squareMask().subList(0, 179);
        IllegalStateException rows = assertThrows(IllegalStateException.class, () -> AsciiIntro.parseMask(shortMask));
        assertTrue(rows.getMessage().contains("179 rows"));

        List<String> badRow = new ArrayList<String>(squareMask());
        badRow.set(3, badRow.get(3).replace('0', 'x'));
        IllegalStateException row = assertThrows(IllegalStateException.class, () -> AsciiIntro.parseMask(badRow));
        assertTrue(row.getMessage().contains("row 4"));
    }

    @Test
    void toneCoolsTowardBlue() {
        assertEquals(0xFFFFFFFF, AsciiIntro.tone(1.0, 1.0, 0.0));
        assertEquals(0x7FC6DBFF, AsciiIntro.tone(0.5, 1.0, 1.0));
    }
}
