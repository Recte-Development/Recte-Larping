package cc.recte.config;

import cc.recte.module.Module;
import cc.recte.module.ModuleManager;
import cc.recte.module.impl.overlay.HudElement;
import cc.recte.module.impl.overlay.HudLayout;
import cc.recte.module.impl.sky.SkyStyle;
import cc.recte.platform.Keys;
import cc.recte.setting.ActionSetting;
import cc.recte.setting.ColorSetting;
import cc.recte.setting.KeySetting;
import cc.recte.setting.Setting;
import cc.recte.theme.InterfacePreferences;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Reads the profiles of the client Recte was ported from, as its profile store keeps them in
 * {@code <config>/<name>-loader/}: {@code profiles/<profile>.json}, {@code active-profile.txt} and the interface
 * preferences in {@code menu.json}. Each profile becomes the Recte profile "Imported <name>" in
 * {@code config/recte/profiles/}, a name Recte's own profiles do not clash with; on a fresh install the active one
 * and the interface preferences are applied too.
 */
public final class ProfileImport {
    private static final Logger LOGGER = LogManager.getLogger(ProfileImport.class);
    private static final String STORE_SUFFIX = "-loader";
    /** The reference's map-art module carries its own name before this word. */
    private static final String MAP_ART_SUFFIX = " maparts";
    /** Settings Recte names differently from the reference, as "Module.reference name" to Recte's name. */
    private static final Map<String, String> RENAMED = new HashMap<String, String>();
    /** The reference's two sky modules, whose style settings both become Recte's Sky "Style". */
    private static final String CUSTOM_SKY = "CustomSky";
    private static final String SKY_SHADER = "Sky Shader";

    /** The HUD switch that shows each element, by element id. */
    private static final Map<String, String> HUD_TOGGLES = new HashMap<String, String>();

    static {
        HUD_TOGGLES.put("watermark", "Watermark");
        HUD_TOGGLES.put("info", "Info Panel");
        HUD_TOGGLES.put("modules", "Module List");
        HUD_TOGGLES.put("effects", "Potions");
        HUD_TOGGLES.put("keybinds", "Keybinds");
        HUD_TOGGLES.put("armor", "Armor");
        HUD_TOGGLES.put("speed", "Speed");
        HUD_TOGGLES.put("cooldowns", "Cooldowns");
        HUD_TOGGLES.put("inventory", "Inventory");
        HUD_TOGGLES.put("keystrokes", "Keystrokes");
        HUD_TOGGLES.put("music", "Music Bar");
        RENAMED.put("Hats.Radius", "Cone Radius");
        RENAMED.put("Hats.Height", "Cone Height");
        RENAMED.put("Hats.Offset", "Cone Offset");
        RENAMED.put("Particle Remover.redstone", "Redstone Dust");
        RENAMED.put("Particle Remover.mobs", "Mob Moods");
    }

    private ProfileImport() {
    }

    /**
     * Converts every profile the store has that Recte has no profile of that name for yet. With {@code fresh}, also
     * applies the store's active profile and interface preferences to the config.
     */
    public static void run(Path recteConfigDir, Config config, ModuleManager modules, boolean fresh) {
        Path store = findStore(recteConfigDir.getParent());
        if (store == null) {
            return;
        }
        Path recteProfiles = recteConfigDir.resolve("profiles");
        String active = activeProfile(store);
        try (DirectoryStream<Path> files = Files.newDirectoryStream(store.resolve("profiles"), "*.json")) {
            for (Path file : files) {
                String name = file.getFileName().toString().replaceFirst("\\.json$", "");
                String imported = importedName(name);
                JsonObject reference = read(file);
                if (reference == null) {
                    continue;
                }
                JsonObject converted = convert(reference, modules);
                Path target = recteProfiles.resolve(imported + ".json");
                if (!Files.exists(target)) {
                    Files.createDirectories(recteProfiles);
                    Files.write(target, converted.toString().getBytes(StandardCharsets.UTF_8));
                    LOGGER.info("Imported profile {} from {}", name, store);
                }
                if (fresh && name.equals(active)) {
                    config.applyProfile(converted);
                    config.gui().addProperty("profile", imported);
                    applyInterface(config, reference, store);
                }
            }
        } catch (IOException e) {
            LOGGER.error("Could not import the profiles in {}", store, e);
        }
    }

    /** Recte's name for an imported profile, within its 32-character limit. */
    static String importedName(String name) {
        String imported = "Imported " + name;
        return imported.length() > 32 ? imported.substring(0, 32).trim() : imported;
    }

    /** The store folder under the game's config folder: a {@code *-loader} folder with a profiles folder. */
    static Path findStore(Path configRoot) {
        if (configRoot == null || !Files.isDirectory(configRoot)) {
            return null;
        }
        try (DirectoryStream<Path> folders = Files.newDirectoryStream(configRoot)) {
            for (Path folder : folders) {
                if (folder.getFileName().toString().endsWith(STORE_SUFFIX)
                        && Files.isDirectory(folder.resolve("profiles"))) {
                    return folder;
                }
            }
        } catch (IOException e) {
            LOGGER.error("Could not look for profiles to import in {}", configRoot, e);
        }
        return null;
    }

    private static String activeProfile(Path store) {
        try {
            String name = new String(Files.readAllBytes(store.resolve("active-profile.txt")), StandardCharsets.UTF_8);
            return name.trim().isEmpty() ? "Default" : name.trim();
        } catch (IOException e) {
            return "Default";
        }
    }

    private static JsonObject read(Path file) {
        try {
            JsonElement json = new JsonParser().parse(new String(Files.readAllBytes(file), StandardCharsets.UTF_8));
            return json.isJsonObject() ? json.getAsJsonObject() : null;
        } catch (IOException | JsonParseException e) {
            LOGGER.warn("Skipped the profile {}, which could not be read", file, e);
            return null;
        }
    }

    /**
     * A reference profile, {@code {"modules":{name:{enabled,keybind,settings}}}}, in Recte's format. Modules are
     * matched by name or search alias; both reference sky modules fill Recte's Sky. Values change encoding where Recte
     * stores them differently: colors as "#AARRGGBB" and keys by name. Modules and settings Recte lacks are dropped.
     */
    static JsonObject convert(JsonObject reference, ModuleManager modules) {
        JsonObject converted = new JsonObject();
        converted.addProperty("version", 1);
        JsonObject out = new JsonObject();
        converted.add("modules", out);
        JsonElement in = reference.get("modules");
        if (in == null || !in.isJsonObject()) {
            return converted;
        }
        for (Map.Entry<String, JsonElement> entry : in.getAsJsonObject().entrySet()) {
            Module module = find(modules, entry.getKey());
            if (module == null || !entry.getValue().isJsonObject()) {
                continue;
            }
            JsonObject source = entry.getValue().getAsJsonObject();
            JsonObject target = out.has(module.name()) ? out.getAsJsonObject(module.name()) : new JsonObject();
            out.add(module.name(), target);
            JsonElement enabled = source.get("enabled");
            if (enabled != null && enabled.isJsonPrimitive() && enabled.getAsJsonPrimitive().isBoolean()) {
                boolean on = enabled.getAsBoolean() || target.has("enabled") && target.get("enabled").getAsBoolean();
                target.addProperty("enabled", on);
            }
            JsonElement keybind = value(module.keybind(), source.get("keybind"));
            if (keybind != null && !target.has("keybind")) {
                target.add("keybind", keybind);
            }
            JsonObject settings = target.has("settings") ? target.getAsJsonObject("settings") : new JsonObject();
            target.add("settings", settings);
            JsonElement sourceSettings = source.get("settings");
            if (sourceSettings == null || !sourceSettings.isJsonObject()) {
                continue;
            }
            for (Map.Entry<String, JsonElement> setting : sourceSettings.getAsJsonObject().entrySet()) {
                String renamed = RENAMED.get(module.name() + "." + setting.getKey());
                Setting<?> match = setting(module, renamed != null ? renamed : setting.getKey());
                JsonElement value = match == null ? null : value(match, setting.getValue());
                if (value != null) {
                    settings.add(match.name(), value);
                }
            }
        }
        skyStyle(in.getAsJsonObject(), out);
        hudLayout(reference, out, modules);
        return converted;
    }

    /**
     * The reference picks a classic sky in CustomSky ("Sky Style") and a shader sky in Sky Shader ("Mode"); Recte's
     * one Style list holds both. An enabled shader sky draws over the classic one there, so it wins here too.
     */
    private static void skyStyle(JsonObject in, JsonObject out) {
        JsonElement sky = out.get("Sky");
        if (sky == null) {
            return;
        }
        SkyStyle shader = skyStyle(in, SKY_SHADER, "Mode", false);
        SkyStyle world = skyStyle(in, CUSTOM_SKY, "Sky Style", true);
        boolean shaderOn = isEnabled(in, SKY_SHADER);
        SkyStyle chosen = shader != null && (shaderOn || world == null) ? shader : world;
        if (chosen != null) {
            sky.getAsJsonObject().getAsJsonObject("settings").addProperty("Style", chosen.option());
        }
    }

    private static SkyStyle skyStyle(JsonObject in, String module, String setting, boolean world) {
        JsonElement entry = in.get(module);
        JsonElement settings = entry != null && entry.isJsonObject() ? entry.getAsJsonObject().get("settings") : null;
        JsonElement value = settings != null && settings.isJsonObject() ? settings.getAsJsonObject().get(setting) : null;
        if (value == null || !value.isJsonPrimitive()) {
            return null;
        }
        for (SkyStyle style : SkyStyle.values()) {
            if (style.isWorld() == world && style.option().endsWith(": " + value.getAsString())) {
                return style;
            }
        }
        return null;
    }

    /**
     * The reference keeps HUD positions in the profile's "ui": {@code hud} maps an element id to its [x, y] fractions
     * and {@code hudStyles} to its scale and whether it is hidden. Recte's element ids and fractions are the same, so
     * they become the HUD module's Layout and its panel switches.
     */
    private static void hudLayout(JsonObject reference, JsonObject out, ModuleManager modules) {
        JsonElement ui = reference.get("ui");
        Module hud = modules.byName("HUD");
        if (ui == null || !ui.isJsonObject() || hud == null) {
            return;
        }
        JsonObject positions = child(ui.getAsJsonObject(), "hud");
        JsonObject styles = child(ui.getAsJsonObject(), "hudStyles");
        StringBuilder layout = new StringBuilder();
        JsonObject settings = new JsonObject();
        for (HudElement element : HudElement.values()) {
            JsonElement at = positions.get(element.id());
            JsonObject style = child(styles, element.id());
            if (at == null && style.entrySet().isEmpty()) {
                continue;
            }
            double scale = number(style.get("scale"), element.defaultScale());
            scale = Math.max(HudLayout.MIN_SCALE, Math.min(HudLayout.MAX_SCALE, scale));
            String entry = format(scale);
            if (at != null && at.isJsonArray() && at.getAsJsonArray().size() == 2) {
                double x = Math.max(0, Math.min(1, at.getAsJsonArray().get(0).getAsDouble()));
                double y = Math.max(0, Math.min(1, at.getAsJsonArray().get(1).getAsDouble()));
                entry = format(x) + "," + format(y) + "," + entry;
            }
            layout.append(layout.length() == 0 ? "" : ";").append(element.id()).append('=').append(entry);
            JsonElement hidden = style.get("hidden");
            String toggle = HUD_TOGGLES.get(element.id());
            if (toggle != null && hidden != null && hidden.isJsonPrimitive()) {
                settings.addProperty(toggle, !hidden.getAsBoolean());
            }
        }
        if (layout.length() == 0) {
            return;
        }
        settings.addProperty("Layout", layout.toString());
        JsonObject target = out.has(hud.name()) ? out.getAsJsonObject(hud.name()) : new JsonObject();
        out.add(hud.name(), target);
        JsonObject existing = target.has("settings") ? target.getAsJsonObject("settings") : new JsonObject();
        target.add("settings", existing);
        for (Map.Entry<String, JsonElement> entry : settings.entrySet()) {
            existing.add(entry.getKey(), entry.getValue());
        }
    }

    private static JsonObject child(JsonObject parent, String name) {
        JsonElement member = parent.get(name);
        return member != null && member.isJsonObject() ? member.getAsJsonObject() : new JsonObject();
    }

    private static double number(JsonElement value, double fallback) {
        return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()
                ? value.getAsDouble() : fallback;
    }

    private static String format(double value) {
        return java.math.BigDecimal.valueOf(Math.round(value * 10000) / 10000.0).stripTrailingZeros()
                .toPlainString();
    }

    private static boolean isEnabled(JsonObject in, String module) {
        JsonElement entry = in.get(module);
        JsonElement enabled = entry != null && entry.isJsonObject() ? entry.getAsJsonObject().get("enabled") : null;
        return enabled != null && enabled.isJsonPrimitive() && enabled.getAsBoolean();
    }

    private static Module find(ModuleManager modules, String name) {
        String wanted = name.toLowerCase(Locale.ROOT);
        if (wanted.endsWith(MAP_ART_SUFFIX)) {
            return modules.byName("Map Art");
        }
        for (Module module : modules.all()) {
            if (module.name().equalsIgnoreCase(name)) {
                return module;
            }
        }
        for (Module module : modules.all()) {
            for (String alias : module.searchAliases()) {
                if (alias.equalsIgnoreCase(name)) {
                    return module;
                }
            }
        }
        return null;
    }

    private static Setting<?> setting(Module module, String name) {
        for (Setting<?> setting : module.settings()) {
            if (setting.name().equalsIgnoreCase(name)) {
                return setting;
            }
        }
        for (Setting<?> setting : module.settings()) {
            if (setting.displayName().equalsIgnoreCase(name)) {
                return setting;
            }
        }
        return null;
    }

    /** The reference value in Recte's encoding for the setting, or null when it does not fit the setting's type. */
    static JsonElement value(Setting<?> setting, JsonElement value) {
        if (value == null || !value.isJsonPrimitive() || setting instanceof ActionSetting) {
            return null;
        }
        JsonPrimitive primitive = value.getAsJsonPrimitive();
        if (setting instanceof ColorSetting && primitive.isNumber()) {
            return new JsonPrimitive(String.format(Locale.ROOT, "#%08X", primitive.getAsLong() & 0xFFFFFFFFL));
        }
        if (setting instanceof KeySetting && primitive.isNumber()) {
            return new JsonPrimitive(Keys.name(primitive.getAsInt()));
        }
        return primitive;
    }

    /** The reference keeps the accent colors in the profile and the rest of the look in menu.json. */
    private static void applyInterface(Config config, JsonObject reference, Path store) {
        JsonObject preferences = new JsonObject();
        JsonObject menu = read(store.resolve("menu.json"));
        if (menu != null) {
            for (Map.Entry<String, JsonElement> entry : menu.entrySet()) {
                preferences.add(entry.getKey(), entry.getValue());
            }
        }
        JsonElement ui = reference.get("ui");
        if (ui != null && ui.isJsonObject()) {
            for (String key : new String[] {"accent", "secondary"}) {
                JsonElement color = ui.getAsJsonObject().get(key);
                if (color != null && color.isJsonPrimitive() && color.getAsJsonPrimitive().isNumber()) {
                    preferences.addProperty(key, String.format(Locale.ROOT, "#%08X", color.getAsLong() & 0xFFFFFFFFL));
                }
            }
        }
        if (!preferences.entrySet().isEmpty()) {
            config.gui().add(InterfacePreferences.STATE, preferences);
            config.markDirty();
        }
    }
}
