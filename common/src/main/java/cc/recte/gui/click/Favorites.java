package cc.recte.gui.click;

import cc.recte.config.Config;
import cc.recte.module.Module;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Starred modules, by name, in the GUI state of config.json rather than in profiles, as the reference keeps them
 * with its interface preferences.
 */
final class Favorites {
    private static final String STATE_FAVORITES = "moduleFavorites";

    private final Config config;
    private final Set<String> names = new LinkedHashSet<String>();

    Favorites(Config config) {
        this.config = config;
        JsonElement saved = config.gui().get(STATE_FAVORITES);
        if (saved != null && saved.isJsonArray()) {
            for (JsonElement name : saved.getAsJsonArray()) {
                if (name.isJsonPrimitive() && name.getAsJsonPrimitive().isString()) {
                    names.add(name.getAsString());
                }
            }
        }
    }

    boolean contains(Module module) {
        return names.contains(module.name());
    }

    void toggle(Module module) {
        if (!names.remove(module.name())) {
            names.add(module.name());
        }
        JsonArray saved = new JsonArray();
        for (String name : names) {
            saved.add(new JsonPrimitive(name));
        }
        config.gui().add(STATE_FAVORITES, saved);
        config.markDirty();
    }

    /** The modules in their order with the starred ones first. */
    List<Module> firstIn(List<Module> modules) {
        List<Module> sorted = new ArrayList<Module>(modules.size());
        for (Module module : modules) {
            if (contains(module)) {
                sorted.add(module);
            }
        }
        for (Module module : modules) {
            if (!contains(module)) {
                sorted.add(module);
            }
        }
        return sorted;
    }

    List<Module> of(List<Module> modules) {
        List<Module> starred = new ArrayList<Module>();
        for (Module module : modules) {
            if (contains(module)) {
                starred.add(module);
            }
        }
        return starred;
    }
}
