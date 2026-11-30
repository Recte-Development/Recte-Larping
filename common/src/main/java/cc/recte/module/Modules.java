package cc.recte.module;

import cc.recte.module.impl.BlockOverlay;
import cc.recte.module.impl.Fog;
import cc.recte.module.impl.HideArmour;
import cc.recte.module.impl.ItemPhysic;
import cc.recte.module.impl.MotionBlur;
import cc.recte.module.impl.NoBlockRotation;
import cc.recte.module.impl.SwingAnimation;
import cc.recte.module.impl.ViewModel;

/** Every module, in click GUI order. */
public final class Modules {
    private Modules() {
    }

    public static void registerAll(ModuleManager manager) {
        manager.register(new HideArmour());
        manager.register(new ViewModel());
        manager.register(new SwingAnimation());
        manager.register(new ItemPhysic());
        manager.register(new NoBlockRotation());
        manager.register(new BlockOverlay());
        manager.register(new MotionBlur());
        manager.register(new Fog());
    }
}
