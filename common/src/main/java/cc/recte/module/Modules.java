package cc.recte.module;

import cc.recte.module.impl.ClickPulse;
import cc.recte.module.impl.CustomCrosshair;
import cc.recte.module.impl.Hud;

/** Every module, in click GUI order. */
public final class Modules {
    private Modules() {
    }

    public static void registerAll(ModuleManager manager) {
        manager.register(new CustomCrosshair());
        manager.register(new ClickPulse());
        manager.register(new Hud());
    }
}
