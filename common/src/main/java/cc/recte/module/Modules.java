package cc.recte.module;

import cc.recte.module.impl.CustomCrosshair;

/** Every module, in click GUI order. */
public final class Modules {
    private Modules() {
    }

    public static void registerAll(ModuleManager manager) {
        manager.register(new CustomCrosshair());
    }
}
