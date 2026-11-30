package cc.recte.module.impl;

import cc.recte.module.Module;
import cc.recte.setting.Setting;

/** Sets a module's setting by its name, as the click GUI and the config do. */
public final class ModuleSettings {
    private ModuleSettings() {
    }

    @SuppressWarnings("unchecked")
    public static <T> void set(Module module, String name, T value) {
        for (Setting<?> setting : module.settings()) {
            if (setting.name().equals(name)) {
                ((Setting<T>) setting).set(value);
                return;
            }
        }
        throw new IllegalArgumentException(module.name() + " has no setting " + name);
    }
}
