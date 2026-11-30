package cc.recte.setting;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TextSettingTest {
    @Test
    void cutsTextToTheMaximumLength() {
        TextSetting setting = new TextSetting("Name", "", "home", 6);
        setting.set("spawn point");
        assertEquals("spawn ", setting.get());
    }

    @Test
    void rejectsADefaultLongerThanTheMaximum() {
        assertThrows(IllegalArgumentException.class, () -> new TextSetting("Name", "", "too long", 3));
    }

    @Test
    void anActionRunsWhenPressed() {
        int[] runs = {0};
        ActionSetting refresh = new ActionSetting("Refresh", "", () -> runs[0]++);
        refresh.run();
        refresh.run();
        assertEquals(2, runs[0]);
    }
}
