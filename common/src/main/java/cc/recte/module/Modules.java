package cc.recte.module;

import cc.recte.module.impl.CustomChat;
import cc.recte.module.impl.MapArt;
import cc.recte.module.impl.SmoothCamera;

/** Every module, in click GUI order. */
public final class Modules {
    private Modules() {
    }

    public static void registerAll(ModuleManager manager) {
        manager.register(new CustomChat());
        manager.register(new SmoothCamera());
        manager.register(new MapArt());
    }
}
