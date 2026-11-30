package cc.recte.platform;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KeysTest {
    private static final int GLFW_KEY_LAST = 348;
    private static final String UNNAMED = Keys.name(Keys.NONE);
    private static final Set<Integer> GLFW_ONLY = new TreeSet<Integer>(Arrays.asList(161, 162, 309, 310, 311, 312, 313, 314));

    @Test
    void everyNamedKeyRoundTripsThroughItsNameAndItsLwjgl2Code() {
        Set<Integer> named = new TreeSet<Integer>();
        for (int key = 0; key <= GLFW_KEY_LAST; key++) {
            String name = Keys.name(key);
            if (!name.equals(UNNAMED)) {
                assertEquals(key, Keys.byName(name), name);
                if (GLFW_ONLY.contains(key)) {
                    assertEquals(0, Keys.toLwjgl2(key), name);
                } else {
                    named.add(key);
                    assertEquals(key, Keys.fromLwjgl2(Keys.toLwjgl2(key)), name);
                }
            }
        }

        Set<Integer> translated = new TreeSet<Integer>();
        for (int code = 1; code <= 255; code++) {
            int key = Keys.fromLwjgl2(code);
            if (key != Keys.NONE) {
                assertEquals(code, Keys.toLwjgl2(key), Keys.name(key));
                assertTrue(translated.add(key), "Two LWJGL 2 codes give " + Keys.name(key));
            }
        }

        assertEquals(named, translated);
    }

    @ParameterizedTest(name = "{0}: GLFW {1}, LWJGL 2 {2}")
    @CsvSource({
            "ESCAPE, 256, 1",
            "0, 48, 11",
            "A, 65, 30",
            "GRAVE_ACCENT, 96, 41",
            "RIGHT_SHIFT, 344, 54",
            "LEFT_ALT, 342, 56",
            "SPACE, 32, 57",
            "CAPS_LOCK, 280, 58",
            "F1, 290, 59",
            "KP_0, 320, 82",
            "F11, 300, 87",
            "F13, 302, 100",
            "F19, 308, 113",
            "KP_ENTER, 335, 156",
            "RIGHT_CONTROL, 345, 157",
            "PRINT_SCREEN, 283, 183",
            "PAUSE, 284, 197",
            "HOME, 268, 199",
            "DELETE, 261, 211",
            "LEFT_SUPER, 343, 219",
            "MENU, 348, 221",
    })
    void matchesGlfwAndLwjgl2Codes(String name, int glfw, int lwjgl2) {
        assertEquals(glfw, Keys.byName(name));
        assertEquals(name, Keys.name(glfw));
        assertEquals(lwjgl2, Keys.toLwjgl2(glfw));
        assertEquals(glfw, Keys.fromLwjgl2(lwjgl2));
    }

    @Test
    void codesAndNamesWithoutAKeyMapToNone() {
        assertEquals(Keys.NONE, Keys.fromLwjgl2(0));
        assertEquals(Keys.NONE, Keys.fromLwjgl2(-1));
        assertEquals(Keys.NONE, Keys.fromLwjgl2(256));
        assertEquals(Keys.NONE, Keys.fromLwjgl2(0x70));
        assertEquals(0, Keys.toLwjgl2(Keys.NONE));
        assertEquals(0, Keys.toLwjgl2(309));
        assertEquals("NONE", Keys.name(Keys.NONE));
        assertEquals("NONE", Keys.name(9999));
        assertEquals(Keys.NONE, Keys.byName("NONE"));
        assertEquals(Keys.NONE, Keys.byName("F26"));
    }

    @ParameterizedTest(name = "{0}: GLFW {1}")
    @CsvSource({"WORLD_1, 161", "WORLD_2, 162", "F20, 309", "F25, 314"})
    void keysLwjgl2CannotReportStillHaveNames(String name, int glfw) {
        assertEquals(glfw, Keys.byName(name));
        assertEquals(name, Keys.name(glfw));
        assertEquals(0, Keys.toLwjgl2(glfw));
    }
}
