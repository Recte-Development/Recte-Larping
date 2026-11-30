package cc.recte.module.impl;

import cc.recte.setting.BooleanSetting;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HideArmourTest {
    @ParameterizedTest(name = "enabled {0}, self only {1}, local player {2}: hides {3}")
    @CsvSource({
            "false, false, true, false",
            "false, false, false, false",
            "true, false, true, true",
            "true, false, false, true",
            "true, true, true, true",
            "true, true, false, false",
    })
    void hidesArmourOnPlayersTheSettingsCover(boolean enabled, boolean selfOnly, boolean localPlayer,
                                              boolean expected) {
        HideArmour module = new HideArmour();
        ((BooleanSetting) module.settings().get(0)).set(selfOnly);
        module.setEnabled(enabled);

        assertEquals(expected, HideArmour.hides(localPlayer));
    }
}
