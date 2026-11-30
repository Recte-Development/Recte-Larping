package cc.recte.module.impl.camera;

import cc.recte.Recte;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Waypoints by world, at most {@link #MAX_PER_WORLD} each, in one JSON file: worlds are keyed "world:<folder>" for
 * singleplayer and "server:<address>" for servers. The file is read on first use and written after every change.
 * Entries that fail to load are skipped after the file is copied aside, so the next save loses nothing; a file
 * that can be neither read nor copied is never written over.
 */
public final class WaypointStore {
    public static final int MAX_PER_WORLD = 256;
    private static final Logger LOGGER = LogManager.getLogger(Recte.NAME);
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final int FORMAT_VERSION = 1;
    private static final String SERVER_PREFIX = "server:";

    private final Path file;
    private final Map<String, List<Waypoint>> waypointsByWorld = new LinkedHashMap<String, List<Waypoint>>();
    private boolean loaded;
    /** The file could be neither read nor copied aside, so writing it would lose what it holds. */
    private boolean readOnly;
    private String saveError = "";

    public WaypointStore(Path file) {
        this.file = file;
    }

    /** The key of a server's list; addresses differing only in case or surrounding spaces share it. */
    public static String serverKey(String address) {
        String trimmed = address == null ? "" : address.trim();
        return SERVER_PREFIX + (trimmed.isEmpty() ? "unknown" : trimmed.toLowerCase(Locale.ROOT));
    }

    /** The key of a singleplayer world's list, by its save folder name. */
    public static String worldKey(String folder) {
        return "world:" + folder;
    }

    /** A copy of the world's waypoints in the order they were added. */
    public List<Waypoint> waypoints(String world) {
        loadIfNeeded();
        List<Waypoint> list = waypointsByWorld.get(world);
        return list == null ? Collections.<Waypoint>emptyList() : new ArrayList<Waypoint>(list);
    }

    public boolean isFull(String world) {
        return waypoints(world).size() >= MAX_PER_WORLD;
    }

    /** The waypoint with that id in the world, or null if there is none. */
    public Waypoint find(String world, String id) {
        for (Waypoint waypoint : waypoints(world)) {
            if (waypoint.id().equals(id)) {
                return waypoint;
            }
        }
        return null;
    }

    /** Throws IllegalArgumentException, with a message for the player, when the world's list is full. */
    public void add(String world, Waypoint waypoint) {
        if (isFull(world)) {
            String place = world.startsWith(SERVER_PREFIX) ? "server" : "world";
            throw new IllegalArgumentException("This " + place + " already has " + MAX_PER_WORLD + " waypoints");
        }
        List<Waypoint> list = waypointsByWorld.get(world);
        if (list == null) {
            list = new ArrayList<Waypoint>();
            waypointsByWorld.put(world, list);
        }
        list.add(waypoint);
        save();
    }

    /** Replaces the waypoint with the same id; returns false if the world has none. */
    public boolean update(String world, Waypoint waypoint) {
        loadIfNeeded();
        List<Waypoint> list = waypointsByWorld.get(world);
        if (list == null) {
            return false;
        }
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id().equals(waypoint.id())) {
                list.set(i, waypoint);
                save();
                return true;
            }
        }
        return false;
    }

    public boolean remove(String world, String id) {
        loadIfNeeded();
        List<Waypoint> list = waypointsByWorld.get(world);
        if (list == null) {
            return false;
        }
        for (Iterator<Waypoint> it = list.iterator(); it.hasNext(); ) {
            if (it.next().id().equals(id)) {
                it.remove();
                if (list.isEmpty()) {
                    waypointsByWorld.remove(world);
                }
                save();
                return true;
            }
        }
        return false;
    }

    /** Why the last save failed, for the player; empty after a successful one. */
    public String saveError() {
        return saveError;
    }

    private void loadIfNeeded() {
        if (loaded) {
            return;
        }
        loaded = true;
        if (!Files.exists(file)) {
            return;
        }
        String text;
        try {
            text = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        } catch (IOException e) {
            readOnly = true;
            LOGGER.error("Could not read " + file + "; waypoint changes will not be saved over it", e);
            return;
        }
        boolean damaged = false;
        try {
            JsonElement root = new JsonParser().parse(text);
            JsonElement worlds = root.isJsonObject() ? root.getAsJsonObject().get("worlds") : null;
            if (worlds == null || !worlds.isJsonObject()) {
                throw new JsonParseException("No \"worlds\" object");
            }
            for (Map.Entry<String, JsonElement> entry : worlds.getAsJsonObject().entrySet()) {
                if (!entry.getValue().isJsonArray()) {
                    damaged = true;
                    continue;
                }
                List<Waypoint> list = new ArrayList<Waypoint>();
                for (JsonElement element : entry.getValue().getAsJsonArray()) {
                    try {
                        list.add(fromJson(element.getAsJsonObject()));
                    } catch (RuntimeException e) {
                        damaged = true;
                    }
                }
                if (!list.isEmpty()) {
                    waypointsByWorld.put(entry.getKey(), list);
                }
            }
        } catch (RuntimeException e) {
            damaged = true;
            waypointsByWorld.clear();
            LOGGER.error("Could not parse " + file + "; starting without waypoints", e);
        }
        if (damaged) {
            preserveDamagedFile();
        }
    }

    private void preserveDamagedFile() {
        Path copy = file.resolveSibling(file.getFileName() + ".invalid-" + System.currentTimeMillis());
        try {
            Files.copy(file, copy);
            LOGGER.warn("Kept the damaged waypoint file as {}", copy);
        } catch (IOException e) {
            readOnly = true;
            LOGGER.error("Could not keep a copy of the damaged waypoint file " + file
                    + "; waypoint changes will not be saved over it", e);
        }
    }

    private static Waypoint fromJson(JsonObject json) {
        JsonElement visible = json.get("visible");
        return new Waypoint(json.get("id").getAsString(), json.get("name").getAsString(), json.get("x").getAsInt(),
                json.get("y").getAsInt(), json.get("z").getAsInt(), json.get("dimension").getAsString(),
                json.get("color").getAsInt(), visible == null || visible.getAsBoolean());
    }

    private static JsonObject toJson(Waypoint waypoint) {
        JsonObject json = new JsonObject();
        json.addProperty("id", waypoint.id());
        json.addProperty("name", waypoint.name());
        json.addProperty("x", waypoint.x());
        json.addProperty("y", waypoint.y());
        json.addProperty("z", waypoint.z());
        json.addProperty("dimension", waypoint.dimension());
        json.addProperty("color", waypoint.color());
        json.addProperty("visible", waypoint.visible());
        return json;
    }

    private void save() {
        JsonObject worlds = new JsonObject();
        for (Map.Entry<String, List<Waypoint>> entry : waypointsByWorld.entrySet()) {
            JsonArray list = new JsonArray();
            for (Waypoint waypoint : entry.getValue()) {
                list.add(toJson(waypoint));
            }
            worlds.add(entry.getKey(), list);
        }
        JsonObject root = new JsonObject();
        root.addProperty("version", FORMAT_VERSION);
        root.add("worlds", worlds);
        if (readOnly) {
            saveError = "Could not save waypoints; see the log.";
            return;
        }
        try {
            write(GSON.toJson(root));
            saveError = "";
        } catch (IOException e) {
            saveError = "Could not save waypoints; see the log.";
            LOGGER.error("Could not save " + file, e);
        }
    }

    private void write(String json) throws IOException {
        Files.createDirectories(file.getParent());
        Path temp = Files.createTempFile(file.getParent(), "waypoints-", ".tmp");
        try {
            Files.write(temp, json.getBytes(StandardCharsets.UTF_8));
            try {
                Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
