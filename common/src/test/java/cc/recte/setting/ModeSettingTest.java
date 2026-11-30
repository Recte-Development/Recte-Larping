package cc.recte.setting;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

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
    void newOptionsKeepTheValueWhileItIsStillOffered() {
        ModeSetting setting = new ModeSetting("Image", "", "None", "None", "a.png", "b.png");
        setting.set("b.png");
        int[] changes = {0};
        setting.onChange(() -> changes[0]++);

        setting.setOptions(Arrays.asList("None", "b.png", "c.png"));
        assertEquals("b.png", setting.get());
        assertEquals(Arrays.asList("None", "b.png", "c.png"), setting.options());
        assertEquals(0, changes[0]);

        setting.setOptions(Arrays.asList("None", "c.png"));
        assertEquals("None", setting.get());
        assertEquals(1, changes[0]);
    }

    @Test
    void newOptionsMustKeepTheDefault() {
        ModeSetting setting = new ModeSetting("Image", "", "None", "None", "a.png");
        assertThrows(IllegalArgumentException.class, () -> setting.setOptions(Arrays.asList("a.png")));
        assertEquals(Arrays.asList("None", "a.png"), setting.options());
    }

    @Test
    void optionsShowTheirLabelOrThemselves() {
        ModeSetting setting = new ModeSetting("Style", "", "Followers", "Followers", "Orbit")
                .labelOption("Followers", "Follower's");
        assertEquals("Follower's", setting.optionLabel("Followers"));
        assertEquals("Orbit", setting.optionLabel("Orbit"));
    }

    @Test
    void rejectsADefaultThatIsNotAnOption() {
        assertThrows(IllegalArgumentException.class, () -> new ModeSetting("Style", "", "Hexagon", "Flat", "Round"));
    }
}
