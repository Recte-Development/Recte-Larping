package cc.recte.module;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ModuleManager {
    private final List<Module> modules = new ArrayList<Module>();
    private final Map<Class<? extends Module>, Module> byType = new HashMap<Class<? extends Module>, Module>();
    private final Map<String, Module> byName = new HashMap<String, Module>();

    public void register(Module module) {
        String key = module.name().toLowerCase(Locale.ROOT);
        if (byName.containsKey(key)) {
            throw new IllegalArgumentException("Duplicate module " + module.name());
        }
        modules.add(module);
        byType.put(module.getClass(), module);
        byName.put(key, module);
    }

    /** In registration order. */
    public List<Module> all() {
        return Collections.unmodifiableList(modules);
    }

    public List<Module> byCategory(Category category) {
        List<Module> result = new ArrayList<Module>();
        for (Module module : modules) {
            if (module.category() == category) {
                result.add(module);
            }
        }
        return result;
    }

    /** Throws {@link IllegalArgumentException} if no module of that class is registered. */
    public <T extends Module> T get(Class<T> type) {
        Module module = byType.get(type);
        if (module == null) {
            throw new IllegalArgumentException("Module not registered: " + type.getName());
        }
        return type.cast(module);
    }

    /** Case-insensitive; null if absent. */
    public Module byName(String name) {
        return byName.get(name.toLowerCase(Locale.ROOT));
    }
}
