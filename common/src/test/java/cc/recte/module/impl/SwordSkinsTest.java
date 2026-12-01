package cc.recte.module.impl;

import cc.recte.module.impl.cosmetic.KnifeAssets;
import cc.recte.setting.ActionSetting;
import cc.recte.setting.Setting;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static cc.recte.module.impl.SettingValues.set;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SwordSkinsTest {
    private final SwordSkins skins = new SwordSkins(new KnifeAssets(), null);

    @Test
    void settingsFollowTheReferencesOrder() {
        List<String> names = new ArrayList<String>();
        for (Setting<?> setting : skins.settings()) {
            names.add(setting.name());
        }

        assertEquals(Arrays.asList("Model", "Finish", "Model Scale", "Hand X", "Hand Y", "Hand Z", "Inspect Key",
                "Inspect Speed", "Idle Motion", "Enchantment Glint", "Reset Defaults"), names);
        assertEquals(Arrays.asList("CS:GO Swords", "Knives", "Sword Models"), skins.searchAliases());
    }

    @Test
    void showsOnlyWhatTheModelUses() {
        assertTrue(setting("Finish").isVisible());
        assertTrue(setting("Idle Motion").isVisible());

        set(skins, "Model", "Luxury Watch");
        assertFalse(setting("Finish").isVisible());
        assertFalse(setting("Idle Motion").isVisible());
        assertTrue(setting("Inspect Key").isVisible());

        set(skins, "Model", "Ledger Nano S");
        assertFalse(setting("Inspect Key").isVisible());
        assertFalse(setting("Inspect Speed").isVisible());
        assertTrue(setting("Enchantment Glint").isVisible());

        set(skins, "Model", "Purple Silicone");
        assertFalse(setting("Enchantment Glint").isVisible());
    }

    @Test
    void resetDefaultsPutsEverySettingBack() {
        set(skins, "Model", "Karambit");
        set(skins, "Finish", "Ice");
        set(skins, "Hand Z", -0.2);
        set(skins, "Idle Motion", false);

        ((ActionSetting) setting("Reset Defaults")).run();

        assertEquals("Bayonet", setting("Model").get());
        assertEquals("Galaxy", setting("Finish").get());
        assertEquals(0.0, setting("Hand Z").get());
        assertEquals(true, setting("Idle Motion").get());
    }

    @Test
    void anUnknownStoredModelReadsAsTheBayonet() {
        set(skins, "Model", "Kukri");

        assertEquals("Bayonet", setting("Model").get());
    }

    private Setting<?> setting(String name) {
        for (Setting<?> setting : skins.settings()) {
            if (setting.name().equals(name)) {
                return setting;
            }
        }
        throw new IllegalArgumentException(name);
    }
}
