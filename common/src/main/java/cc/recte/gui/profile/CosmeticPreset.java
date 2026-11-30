package cc.recte.gui.profile;

import cc.recte.config.Config;
import cc.recte.module.Module;
import cc.recte.module.ModuleManager;
import cc.recte.setting.Setting;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The Recte Preset: one switch that gives the cosmetic modules a purple look and, switched off, puts back what it
 * changed. What it replaced is kept in the GUI state of config.json, so it can still be switched off after a
 * restart, and profiles are always saved with those values instead of the preset's.
 */
public final class CosmeticPreset {
    public static final String NAME = "Recte Preset";
    private static final String STATE_PRESET = "preset";
    private static final String PREVIOUS = "previous";
    /** Per module, the values it sets, in config.json's format; modules this build lacks are skipped. */
    private static final Map<String, JsonObject> VALUES = new LinkedHashMap<String, JsonObject>();

    static {
        VALUES.put("CustomSky", values("Sky Style", "Nebula", "Nebula Brightness", 0.75, "Nebula Saturation", 0.85,
                "Nebula Intensity", 0.65, "Nebula Motion", "Flow", "Nebula Animation Speed", 1.0,
                "Nebula Flow Strength", 0.35, "Nebula Scale", 1.0, "Nebula Color", "#FFFFFFFF",
                "Nebula Rotation Speed", 0.02, "Match Fog", true, "Clouds", false));
        VALUES.put("SelfVisuals", values("Style", "Outline", "Model Opacity", 0.85, "Outline", true,
                "Outline Color", "#FFF0E8FF", "Outline Thickness", 1.5, "Outline Opacity", 0.8, "Outline Bloom", true,
                "Model Bloom", false, "Third Person", true));
        VALUES.put("Player Trail", values("Style", "Glow", "Player", true, "Width", 0.09, "Lifetime", 0.8,
                "Bloom", true, "Smoothing", true, "Color", "#FFE0CFFF", "Gradient", "#FF874FCC",
                "Trail Particles", true));
        VALUES.put("HitFX", values("Preset", "Energy", "Particles", true, "Hit Rings", true, "Amount", 14.0,
                "Size", 0.07, "Lifetime", 0.6, "Bloom", true, "Color", "#FFD8C4FF", "Gradient", "#FF8645CD",
                "Ring Size", 0.7, "Ring Fade", 0.55));
        VALUES.put("JumpFX", values("Mode", "Terrain", "Color Theme", "Custom", "Color", "#FFC6A4F5",
                "Maximum Radius", 3.0, "Pulse Duration", 0.9, "Opacity", 0.7, "Glow Intensity", 0.55));
        VALUES.put("WorldColor", values("Ambient Color", "#FFAE79FF", "Ambient Strength", 0.65, "Tint", "#FFE8D9FF",
                "Shadow Tint", "#FFCCAEF4", "Highlight Tint", "#FFF1E8FF", "Saturation", 0.85, "Contrast", 1.0,
                "Exposure", 0.05, "Gamma", 1.0, "Vignette", 0.08));
        VALUES.put("Ambient Particles", values("Style", "Both", "Radius", 12.0, "Height", 10.0, "Density", 160.0,
                "Lifetime", 5.0, "Speed", 1.5, "Size", 0.05, "Comet Count", 12.0, "Vertical Travel", 3.0,
                "Sideways Travel", 2.5, "Motion Period", 5.0, "Maximum Particles", 1536.0, "Trail Length", 0.8,
                "Trail Width", 0.025, "Color", "#FFE8D9FF", "Tail Color", "#FF9854EA", "Opacity", 0.7,
                "Bloom", true));
    }

    private final Config config;
    private final ModuleManager modules;

    public CosmeticPreset(Config config, ModuleManager modules) {
        this.config = config;
        this.modules = modules;
    }

    /** Pairs of setting name and value. */
    private static JsonObject values(Object... pairs) {
        JsonObject settings = new JsonObject();
        for (int i = 0; i < pairs.length; i += 2) {
            Object value = pairs[i + 1];
            JsonPrimitive json = value instanceof Boolean ? new JsonPrimitive((Boolean) value)
                    : value instanceof Number ? new JsonPrimitive((Number) value) : new JsonPrimitive((String) value);
            settings.add((String) pairs[i], json);
        }
        return settings;
    }

    public boolean isOn() {
        JsonElement state = config.gui().get(STATE_PRESET);
        return state != null && state.isJsonObject() && state.getAsJsonObject().has(PREVIOUS);
    }

    public void toggle() {
        if (isOn()) {
            turnOff();
        } else {
            turnOn();
        }
    }

    /** Records what the preset replaces, then sets its values and turns its modules on. */
    public void turnOn() {
        if (isOn()) {
            return;
        }
        JsonObject live = modulesOf(config.profile());
        JsonObject previous = new JsonObject();
        JsonObject applied = new JsonObject();
        for (Map.Entry<String, JsonObject> entry : VALUES.entrySet()) {
            Module module = modules.byName(entry.getKey());
            if (module == null) {
                continue;
            }
            JsonObject liveSettings = child(child(live, module.name()), "settings");
            JsonObject before = new JsonObject();
            JsonObject after = new JsonObject();
            for (Setting<?> setting : module.settings()) {
                JsonElement value = entry.getValue().get(setting.name());
                if (value != null && liveSettings.has(setting.name())) {
                    before.add(setting.name(), liveSettings.get(setting.name()));
                    after.add(setting.name(), value);
                }
            }
            previous.add(module.name(), entryOf(module.isEnabled(), before));
            applied.add(module.name(), entryOf(true, after));
        }
        JsonObject state = new JsonObject();
        state.add(PREVIOUS, previous);
        config.gui().add(STATE_PRESET, state);
        config.applyProfile(profileOf(applied));
    }

    /** Puts back every value and on or off state the preset replaced, discarding edits made since. */
    public void turnOff() {
        if (!isOn()) {
            return;
        }
        JsonObject previous = child(config.gui().getAsJsonObject(STATE_PRESET), PREVIOUS);
        config.gui().remove(STATE_PRESET);
        config.applyProfile(profileOf(previous));
    }

    /** A copy of the profile with the values the preset replaced in place of the preset's own. */
    public JsonObject withoutPreset(JsonObject profile) {
        if (!isOn()) {
            return profile;
        }
        JsonObject previous = child(config.gui().getAsJsonObject(STATE_PRESET), PREVIOUS);
        JsonObject written = new JsonObject();
        for (Map.Entry<String, JsonElement> module : modulesOf(profile).entrySet()) {
            JsonObject replaced = child(previous, module.getKey());
            if (!module.getValue().isJsonObject() || replaced.entrySet().isEmpty()) {
                written.add(module.getKey(), module.getValue());
                continue;
            }
            JsonObject entry = new JsonObject();
            for (Map.Entry<String, JsonElement> field : module.getValue().getAsJsonObject().entrySet()) {
                entry.add(field.getKey(), field.getValue());
            }
            JsonObject settings = new JsonObject();
            for (Map.Entry<String, JsonElement> setting : child(entry, "settings").entrySet()) {
                settings.add(setting.getKey(), setting.getValue());
            }
            for (Map.Entry<String, JsonElement> setting : child(replaced, "settings").entrySet()) {
                settings.add(setting.getKey(), setting.getValue());
            }
            entry.add("enabled", replaced.get("enabled"));
            entry.add("settings", settings);
            written.add(module.getKey(), entry);
        }
        JsonObject copy = new JsonObject();
        for (Map.Entry<String, JsonElement> field : profile.entrySet()) {
            copy.add(field.getKey(), field.getValue());
        }
        copy.add("modules", written);
        return copy;
    }

    private static JsonObject entryOf(boolean enabled, JsonObject settings) {
        JsonObject entry = new JsonObject();
        entry.addProperty("enabled", enabled);
        entry.add("settings", settings);
        return entry;
    }

    private static JsonObject profileOf(JsonObject moduleEntries) {
        JsonObject profile = new JsonObject();
        profile.add("modules", moduleEntries);
        return profile;
    }

    private static JsonObject modulesOf(JsonObject profile) {
        return child(profile, "modules");
    }

    private static JsonObject child(JsonObject parent, String name) {
        JsonElement member = parent == null ? null : parent.get(name);
        return member != null && member.isJsonObject() ? member.getAsJsonObject() : new JsonObject();
    }
}
