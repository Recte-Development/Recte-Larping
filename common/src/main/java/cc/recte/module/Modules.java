package cc.recte.module;

import cc.recte.module.impl.CustomChat;
import cc.recte.module.impl.HideArmour;
import cc.recte.module.impl.ItemPhysic;
import cc.recte.module.impl.MapArt;
import cc.recte.module.impl.SmoothCamera;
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
        manager.register(new CustomChat());
        manager.register(new SmoothCamera());
        manager.register(new MapArt());
    }
}
