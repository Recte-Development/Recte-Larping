package cc.recte.module.impl;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;

class BoobsAndButtTest {
    @ParameterizedTest(name = "self {0}, others {1}, local player {2}, spectator {3}: shown {4}")
    @CsvSource({
            "true, false, true, false, true",
            "true, false, true, true, true",
            "false, true, true, false, false",
            "false, false, false, false, false",
            "false, true, false, false, true",
            "true, true, false, true, false",
    })
    void showsOnThePlayersTheSettingsCover(boolean self, boolean others, boolean localPlayer, boolean spectator,
                                          boolean shown) {
        BoobsAndButt module = new BoobsAndButt();
        module.setEnabled(true);
        SettingValues.set(module, "Self", self);
        SettingValues.set(module, "Other Players", others);
        SettingValues.set(module, "Size", 1.5);
        SettingValues.set(module, "Butt Size", 0.75);

        assertEquals(shown ? 1.5f : 0f, module.boobsSize(localPlayer, spectator));
        assertEquals(shown ? 0.75f : 0f, module.buttSize(localPlayer, spectator));
    }

    @Test
    void eachShapeAndTheJiggleTurnOffOnItsOwn() {
        BoobsAndButt module = new BoobsAndButt();
        assertEquals(0f, module.boobsSize(true, false));
        assertEquals(0f, module.jiggleStrength());

        module.setEnabled(true);
        SettingValues.set(module, "Boobs", false);
        SettingValues.set(module, "Jiggle Strength", 2.0);
        assertEquals(0f, module.boobsSize(true, false));
        assertEquals(1f, module.buttSize(true, false));
        assertEquals(2f, module.jiggleStrength());

        SettingValues.set(module, "Jiggle Physics", false);
        assertEquals(0f, module.jiggleStrength());
    }

    @Test
    void eachPlayerKeepsItsOwnSprings() {
        BoobsAndButt module = new BoobsAndButt();
        Object player = new Object();
        assertSame(module.physics(player), module.physics(player));
        assertNotSame(module.physics(player), module.physics(new Object()));
    }
}
