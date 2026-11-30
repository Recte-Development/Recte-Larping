package cc.recte.module.impl;

import cc.recte.module.Module;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;
import cc.recte.setting.Setting;

/** Sets module settings by name, as the click GUI and config do. */
final class SettingValues {
    private SettingValues() {
    }

    static void set(Module module, String name, double value) {
        ((NumberSetting) find(module, name)).set(value);
    }

    static void set(Module module, String name, boolean value) {
        ((BooleanSetting) find(module, name)).set(value);
    }

    static void set(Module module, String name, String value) {
        ((ModeSetting) find(module, name)).set(value);
    }

    static double number(Module module, String name) {
        return ((NumberSetting) find(module, name)).get();
    }

    private static Setting<?> find(Module module, String name) {
        for (Setting<?> setting : module.settings()) {
            if (setting.name().equals(name)) {
                return setting;
            }
        }
        throw new IllegalArgumentException("No setting " + name + " on " + module.name());
    }
}
