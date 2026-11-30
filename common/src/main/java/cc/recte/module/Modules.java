package cc.recte.module;

import cc.recte.module.impl.BlockOverlay;
import cc.recte.module.impl.Fog;
import cc.recte.module.impl.MotionBlur;
import cc.recte.module.impl.NoBlockRotation;

/** Every module, in click GUI order. */
public final class Modules {
    private Modules() {
    }

    public static void registerAll(ModuleManager manager) {
        manager.register(new NoBlockRotation());
        manager.register(new BlockOverlay());
        manager.register(new MotionBlur());
        manager.register(new Fog());
    }
}
