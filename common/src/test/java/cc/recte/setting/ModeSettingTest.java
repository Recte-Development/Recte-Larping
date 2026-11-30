package cc.recte.setting;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ModeSettingTest {
    @Test
    void unknownValuesFallBackToTheDefault() {
        ModeSetting setting = new ModeSetting("Style", "", "Round", "Flat", "Round", "Sharp");
        setting.set("Sharp");
        assertEquals("Sharp", setting.get());

        setting.set("Hexagon");
        assertEquals("Round", setting.get());
    }

    @Test
    void rejectsADefaultThatIsNotAnOption() {
        assertThrows(IllegalArgumentException.class, () -> new ModeSetting("Style", "", "Hexagon", "Flat", "Round"));
    }
}
