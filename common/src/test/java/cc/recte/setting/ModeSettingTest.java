package cc.recte.setting;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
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
    void oldNamesLoadAsTheOptionTheyBecame() {
        ModeSetting setting = new ModeSetting("Style", "", "Dot", "Dot", "67", "Tung Tung")
                .aliasOption("6-7", "67")
                .aliasOption("Custom Image", "Tung Tung");
        setting.set("6-7");
        assertEquals("67", setting.get());
        setting.set("Custom Image");
        assertEquals("Tung Tung", setting.get());
        assertEquals(Arrays.asList("Dot", "67", "Tung Tung"), setting.options());
    }

    @Test
    void rejectsAnAliasForAnUnknownOption() {
        ModeSetting setting = new ModeSetting("Style", "", "Dot", "Dot", "67");
        assertThrows(IllegalArgumentException.class, () -> setting.aliasOption("6-7", "Six Seven"));
    }

    @Test
    void optionsHaveTheirIconOrNone() {
        ModeSetting setting = new ModeSetting("Slot 1", "", "Floss", "Floss", "Empty")
                .iconOption("Floss", "textures/gui/emotes/floss.png");
        assertEquals("textures/gui/emotes/floss.png", setting.optionIcon("Floss"));
        assertNull(setting.optionIcon("Empty"));
    }

    @Test
    void rejectsADefaultThatIsNotAnOption() {
        assertThrows(IllegalArgumentException.class, () -> new ModeSetting("Style", "", "Hexagon", "Flat", "Round"));
    }
}
