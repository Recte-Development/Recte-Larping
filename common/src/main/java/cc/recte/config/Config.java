package cc.recte.config;

import cc.recte.Recte;
import cc.recte.module.Module;
import cc.recte.module.ModuleManager;
import cc.recte.platform.Keys;
import cc.recte.setting.ActionSetting;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ColorSetting;
import cc.recte.setting.KeySetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;
import cc.recte.setting.Setting;
import cc.recte.setting.TextSetting;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSyntaxException;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import java.util.Map;
import java.util.function.LongSupplier;
import java.util.regex.Pattern;

/**
 * Module state and the click GUI's state, kept in one JSON file. Changes are saved a second after the last one, so
 * dragging a slider writes the file once.
 */
public final class Config {
    private static final Logger LOGGER = LogManager.getLogger(Recte.NAME);
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Pattern COLOR = Pattern.compile("#[0-9A-Fa-f]{8}");
    private static final int VERSION = 1;
    private static final long SAVE_DELAY_MILLIS = 1000;

    private final Path file;
    private final ModuleManager modules;
    private final LongSupplier millis;
    private final JsonObject gui = new JsonObject();
    private final JsonObject savedModules = new JsonObject();
    private boolean dirty;
    private long lastChange;

    /** The clock counts milliseconds from any fixed origin; it only times the save delay. */
    public Config(Path file, ModuleManager modules, LongSupplier millis) {
        this.file = file;
        this.modules = modules;
        this.millis = millis;
    }

    /**
     * Applies the file to the registered modules and the GUI state, then saves their later changes. Call once,
     * after every module is registered. A file that does not parse is moved to {@code <file>.corrupt} and the
     * defaults stay; one that cannot be read throws {@link UncheckedIOException}, since saving over it would lose it.
     */
    public void load() {
        JsonObject root = new JsonObject();
        try {
            root = parse(new String(Files.readAllBytes(file), StandardCharsets.UTF_8));
        } catch (NoSuchFileException e) {
            // First start: nothing saved yet.
        } catch (JsonParseException e) {
            setAside(e);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read " + file, e);
        }
        apply(root);
        for (Module module : modules.all()) {
            module.onChange(this::markDirty);
        }
    }

    /** Free-form state the click GUI keeps between sessions. Call {@link #markDirty} after changing it. */
    public JsonObject gui() {
        return gui;
    }

    /**
     * The live module state in this file's format, {@code {"version":1,"modules":{...}}}, keeping modules and
     * settings this build does not have. It shares their unchanged entries with this config, so treat it as
     * read-only.
     */
    public JsonObject profile() {
        JsonObject profile = toJson();
        profile.remove("gui");
        return profile;
    }

    /**
     * Applies a profile's modules as {@link #load} applies the file: listed modules and settings change, missing ones
     * keep their current state, and modules this build does not have are kept for writing back. Schedules a save.
     */
    public void applyProfile(JsonObject profile) {
        applyModules(object(profile, "modules"));
        markDirty();
    }

    /** Schedules a save. Module changes call this on their own. */
    public void markDirty() {
        dirty = true;
        lastChange = millis.getAsLong();
    }

    /** Saves once a second has passed since the last change. Called every client tick. */
    public void onTick() {
        if (dirty && millis.getAsLong() - lastChange >= SAVE_DELAY_MILLIS) {
            save();
        }
    }

    /**
     * Writes the file now, through a temporary file so a crash cannot leave half a config behind. A failure is logged
     * rather than thrown, since saves run inside the game loop and at shutdown; the next change or shutdown retries.
     */
    public void save() {
        dirty = false;
        try {
            write();
        } catch (IOException e) {
            LOGGER.error("Could not save " + file, e);
        }
    }

    private static JsonObject parse(String text) {
        JsonElement root = new JsonParser().parse(text);
        if (!root.isJsonObject()) {
            // Gson reads an empty file as JSON null.
            throw new JsonSyntaxException("Expected a JSON object at the top level");
        }
        return root.getAsJsonObject();
    }

    private void setAside(JsonParseException error) {
        Path corrupt = file.resolveSibling(file.getFileName() + ".corrupt");
        try {
            Files.move(file, corrupt, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not move unparsable " + file + " to " + corrupt, e);
        }
        LOGGER.error("Could not parse {}, moved it to {} and started from defaults: {}", file, corrupt,
                error.getMessage());
    }

    private void apply(JsonObject root) {
        applyModules(object(root, "modules"));
        for (Map.Entry<String, JsonElement> entry : object(root, "gui").entrySet()) {
            gui.add(entry.getKey(), entry.getValue());
        }
    }

    private void applyModules(JsonObject applied) {
        for (Map.Entry<String, JsonElement> entry : applied.entrySet()) {
            savedModules.add(entry.getKey(), entry.getValue());
        }
        for (Module module : modules.all()) {
            JsonObject saved = object(applied, module.name());
            JsonObject savedSettings = object(saved, "settings");
            for (Setting<?> setting : module.settings()) {
                decode(setting, savedSettings.get(setting.name()));
            }
            decode(module.keybind(), saved.get("keybind"));
            // Last, so onEnable sees the loaded settings.
            JsonElement enabled = saved.get("enabled");
            if (enabled != null && enabled.isJsonPrimitive() && enabled.getAsJsonPrimitive().isBoolean()) {
                module.setEnabled(enabled.getAsBoolean());
            }
        }
    }

    /** The member if it is an object, otherwise an empty one, so a missing or mistyped section keeps the defaults. */
    private static JsonObject object(JsonObject parent, String name) {
        JsonElement member = parent.get(name);
        return member != null && member.isJsonObject() ? member.getAsJsonObject() : new JsonObject();
    }

    /**
     * Sets a setting from its value in this file's format. Skips missing values and values of the wrong type, so the
     * setting keeps its current value.
     */
    public static void decode(Setting<?> setting, JsonElement json) {
        if (json == null || !json.isJsonPrimitive()) {
            return;
        }
        JsonPrimitive value = json.getAsJsonPrimitive();
        if (setting instanceof BooleanSetting && value.isBoolean()) {
            ((BooleanSetting) setting).set(value.getAsBoolean());
        } else if (setting instanceof NumberSetting && value.isNumber()) {
            ((NumberSetting) setting).set(value.getAsDouble());
        } else if (setting instanceof TextSetting && value.isString()) {
            ((TextSetting) setting).set(value.getAsString());
        } else if (setting instanceof ModeSetting && value.isString()) {
            ((ModeSetting) setting).set(value.getAsString());
        } else if (setting instanceof ColorSetting && value.isString() && COLOR.matcher(value.getAsString()).matches()) {
            ((ColorSetting) setting).set(Integer.parseUnsignedInt(value.getAsString().substring(1), 16));
        } else if (setting instanceof KeySetting && value.isString()) {
            int key = Keys.byName(value.getAsString());
            // byName answers NONE for names it does not know as well; only a saved "NONE" unbinds.
            if (Keys.name(key).equals(value.getAsString())) {
                ((KeySetting) setting).set(key);
            }
        }
    }

    private void write() throws IOException {
        Path temp = file.resolveSibling(file.getFileName() + ".tmp");
        ByteBuffer bytes = ByteBuffer.wrap(GSON.toJson(toJson()).getBytes(StandardCharsets.UTF_8));
        try (FileChannel channel = FileChannel.open(temp, StandardOpenOption.CREATE, StandardOpenOption.WRITE,
                StandardOpenOption.TRUNCATE_EXISTING)) {
            while (bytes.hasRemaining()) {
                channel.write(bytes);
            }
            // On disk before the rename, so a power cut cannot leave the renamed file without its data.
            channel.force(true);
        }
        try {
            Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /**
     * Starts from what was loaded, so modules and settings this build does not have (another Minecraft version's
     * jar may share the file) are written back unchanged.
     */
    private JsonObject toJson() {
        JsonObject written = new JsonObject();
        for (Map.Entry<String, JsonElement> entry : savedModules.entrySet()) {
            written.add(entry.getKey(), entry.getValue());
        }
        for (Module module : modules.all()) {
            JsonObject settings = new JsonObject();
            for (Map.Entry<String, JsonElement> entry : object(object(savedModules, module.name()), "settings").entrySet()) {
                settings.add(entry.getKey(), entry.getValue());
            }
            for (Setting<?> setting : module.settings()) {
                if (!(setting instanceof ActionSetting)) {
                    settings.add(setting.name(), encode(setting));
                }
            }
            JsonObject saved = new JsonObject();
            saved.addProperty("enabled", module.isEnabled());
            saved.add("keybind", encode(module.keybind()));
            saved.add("settings", settings);
            written.add(module.name(), saved);
        }
        JsonObject root = new JsonObject();
        root.addProperty("version", VERSION);
        root.add("modules", written);
        root.add("gui", gui);
        return root;
    }

    /** A setting's value in this file's format: colors as "#AARRGGBB", keys by name. */
    public static JsonPrimitive encode(Setting<?> setting) {
        if (setting instanceof BooleanSetting) {
            return new JsonPrimitive(((BooleanSetting) setting).isOn());
        }
        if (setting instanceof NumberSetting) {
            return new JsonPrimitive(((NumberSetting) setting).get());
        }
        if (setting instanceof ModeSetting) {
            return new JsonPrimitive(((ModeSetting) setting).get());
        }
        if (setting instanceof TextSetting) {
            return new JsonPrimitive(((TextSetting) setting).get());
        }
        if (setting instanceof ColorSetting) {
            return new JsonPrimitive(String.format(Locale.ROOT, "#%08X", ((ColorSetting) setting).argb()));
        }
        if (setting instanceof KeySetting) {
            return new JsonPrimitive(Keys.name(((KeySetting) setting).key()));
        }
        throw new IllegalArgumentException("No config format for " + setting.getClass().getName() + " " + setting.name());
    }
}
