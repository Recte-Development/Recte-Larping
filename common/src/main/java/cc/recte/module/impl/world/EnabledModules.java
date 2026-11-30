package cc.recte.module.impl.world;

import cc.recte.Recte;
import cc.recte.module.Module;
import cc.recte.module.ModuleManager;

/** Module lookup for version hooks, which can run before {@link Recte#init} has registered the modules. */
public final class EnabledModules {
    private EnabledModules() {
    }

    /** The registered module of that class while it is enabled; null while it is off or before Recte.init. */
    public static <T extends Module> T get(Class<T> type) {
        ModuleManager modules = Recte.modules();
        if (modules.all().isEmpty()) {
            return null;
        }
        T module = modules.get(type);
        return module.isEnabled() ? module : null;
    }
}
