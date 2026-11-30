package cc.recte.gui.profile;

import cc.recte.config.Config;
import cc.recte.module.Module;
import cc.recte.module.ModuleManager;
import cc.recte.setting.Setting;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.DirectoryIteratorException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Named copies of the module state in {@code config/recte/profiles/<name>.json}. config.json stays the active
 * profile's live file and the GUI state names it; loading another profile first writes the live state to the
 * active one's file, so switching back finds it as it was left.
 */
public final class Profiles {
    public static final String DEFAULT = "Default";
    private static final String STATE_PROFILE = "profile";
    private static final String SUFFIX = ".json";
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9 _-]{1,32}");
    private static final Pattern WINDOWS_DEVICE = Pattern.compile("(?i)(con|prn|aux|nul|com[1-9]|lpt[1-9])");
    private static final long MAX_BYTES = 4L * 1024 * 1024;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Path folder;
    private final Config config;
    private final ModuleManager modules;
    private final CosmeticPreset preset;

    public Profiles(Path folder, Config config, ModuleManager modules, CosmeticPreset preset) {
        this.folder = folder;
        this.config = config;
        this.modules = modules;
        this.preset = preset;
    }

    /** Throws with the message the GUI shows unless the name can name a profile file on every system. */
    public static void checkName(String name) {
        if (!NAME.matcher(name).matches() || !name.trim().equals(name)) {
            throw new IllegalArgumentException("Profile name must be 1-32 letters, digits, spaces, _ or -");
        }
        if (WINDOWS_DEVICE.matcher(name).matches()) {
            throw new IllegalArgumentException(name + " is a name Windows reserves");
        }
    }

    private static boolean isName(String name) {
        try {
            checkName(name);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    public String active() {
        JsonElement saved = config.gui().get(STATE_PROFILE);
        if (saved != null && saved.isJsonPrimitive() && saved.getAsJsonPrimitive().isString()
                && isName(saved.getAsString())) {
            return saved.getAsString();
        }
        return DEFAULT;
    }

    /** Saved profile names sorted ignoring case, with the active one even before its first save. */
    public List<String> names() throws IOException {
        List<String> names = new ArrayList<String>();
        if (Files.isDirectory(folder)) {
            try (DirectoryStream<Path> files = Files.newDirectoryStream(folder, "*" + SUFFIX)) {
                for (Path file : files) {
                    String fileName = file.getFileName().toString();
                    String name = fileName.substring(0, fileName.length() - SUFFIX.length());
                    if (isName(name) && Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
                        names.add(name);
                    }
                }
            } catch (DirectoryIteratorException e) {
                throw e.getCause();
            }
        }
        if (find(names, active()) == null) {
            names.add(active());
        }
        Collections.sort(names, String.CASE_INSENSITIVE_ORDER);
        return names;
    }

    /** Whether the profile has a file yet; the active one may live only in config.json. */
    public boolean isSaved(String name) {
        return Files.isRegularFile(file(name), LinkOption.NOFOLLOW_LINKS);
    }

    /** Replaces the live settings with the profile's; on the active profile, goes back to its last save. */
    public void load(String name) throws IOException {
        JsonObject profile = read(name);
        preset.turnOff();
        if (!name.equals(active())) {
            write(active(), live());
        }
        config.applyProfile(profile);
        setActive(name);
    }

    /** Overwrites the profile's file with the live settings; the active profile stays as it is. */
    public void save(String name) throws IOException {
        checkName(name);
        write(name, live());
    }

    /** Saves the live settings under a new name without loading it. */
    public void saveAs(String name) throws IOException {
        checkNew(name);
        write(name, live());
    }

    /** Copies a profile under a new name; a copy of the active profile takes the live settings. */
    public void duplicate(String from, String to) throws IOException {
        checkNew(to);
        write(to, from.equals(active()) ? live() : read(from));
    }

    public void rename(String from, String to) throws IOException {
        checkName(to);
        if (from.equals(to)) {
            return;
        }
        String taken = find(names(), to);
        if (taken != null && !taken.equals(from)) {
            throw new IllegalArgumentException("That profile name already exists");
        }
        boolean active = from.equals(active());
        if (isSaved(from)) {
            Files.move(file(from), file(to));
        } else if (!active) {
            throw new NoSuchFileException(file(from).toString());
        }
        if (active) {
            setActive(to);
        }
    }

    public void delete(String name) throws IOException {
        if (name.equals(active())) {
            throw new IllegalArgumentException("Load another profile before deleting the current one");
        }
        Files.delete(file(name));
    }

    /** Puts every module back to its default settings and keybind, and off. Saved profiles keep theirs. */
    public void resetModules() {
        preset.turnOff();
        for (Module module : modules.all()) {
            for (Setting<?> setting : module.settings()) {
                setting.reset();
            }
            module.keybind().reset();
            module.setEnabled(false);
        }
    }

    private void checkNew(String name) throws IOException {
        checkName(name);
        if (find(names(), name) != null) {
            throw new IllegalArgumentException("That profile name already exists");
        }
    }

    /** The listed name equal to {@code name} ignoring case, as Windows compares file names; null if none. */
    private static String find(List<String> names, String name) {
        for (String listed : names) {
            if (listed.equalsIgnoreCase(name)) {
                return listed;
            }
        }
        return null;
    }

    private JsonObject live() {
        return preset.withoutPreset(config.profile());
    }

    private void setActive(String name) {
        config.gui().addProperty(STATE_PROFILE, name);
        config.markDirty();
    }

    private Path file(String name) {
        return folder.resolve(name + SUFFIX);
    }

    private JsonObject read(String name) throws IOException {
        checkName(name);
        Path file = file(name);
        if (Files.size(file) > MAX_BYTES) {
            throw new IOException(name + " is over 4 MiB");
        }
        try {
            JsonElement root = new JsonParser().parse(new String(Files.readAllBytes(file), StandardCharsets.UTF_8));
            if (!root.isJsonObject() || !root.getAsJsonObject().has("modules")) {
                throw new IOException(name + " is not a Recte profile");
            }
            return root.getAsJsonObject();
        } catch (JsonParseException e) {
            throw new IOException(name + " is not valid JSON", e);
        }
    }

    /** Through a temporary file, so a crash cannot leave half a profile behind. */
    private void write(String name, JsonObject profile) throws IOException {
        checkName(name);
        Files.createDirectories(folder);
        Path temp = folder.resolve(name + SUFFIX + ".tmp");
        Files.write(temp, GSON.toJson(profile).getBytes(StandardCharsets.UTF_8));
        try {
            Files.move(temp, file(name), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temp, file(name), StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
