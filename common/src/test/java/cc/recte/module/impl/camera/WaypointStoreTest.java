package cc.recte.module.impl.camera;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaypointStoreTest {
    private static final String WORLD = WaypointStore.worldKey("New World");
    private static final String SERVER = WaypointStore.serverKey("play.example.net");

    @TempDir
    Path dir;

    @Test
    void waypointsSurviveARestartInOrder() {
        WaypointStore store = new WaypointStore(file());
        store.add(WORLD, waypoint("a", "Home", 1, 64, -2, "minecraft:overworld", 0xFF7CC4FF, true));
        store.add(WORLD, waypoint("b", "Fortress", 80, 40, 10, "minecraft:the_nether", 0xFFFF8A8A, false));
        store.add(SERVER, waypoint("c", "Spawn", 0, 70, 0, "minecraft:overworld", 0xFF8FE3BE, true));

        WaypointStore reloaded = new WaypointStore(file());
        List<Waypoint> world = reloaded.waypoints(WORLD);

        assertEquals(2, world.size());
        Waypoint fortress = world.get(1);
        assertEquals("b", fortress.id());
        assertEquals("Fortress", fortress.name());
        assertEquals(new Coordinates.BlockPos(80, 40, 10), fortress.position());
        assertEquals("minecraft:the_nether", fortress.dimension());
        assertEquals(0xFFFF8A8A, fortress.color());
        assertFalse(fortress.visible());
        assertEquals("Home", world.get(0).name());
        assertEquals("Spawn", reloaded.waypoints(SERVER).get(0).name());
        assertEquals("", reloaded.saveError());
    }

    @Test
    void serverAddressesShareAListRegardlessOfCaseAndSpaces() {
        assertEquals("server:play.example.net", WaypointStore.serverKey("  Play.Example.NET "));
        assertEquals("server:unknown", WaypointStore.serverKey(" "));
        assertEquals("server:unknown", WaypointStore.serverKey(null));
    }

    @Test
    void updatesAndRemovalsAreSaved() {
        WaypointStore store = new WaypointStore(file());
        store.add(WORLD, waypoint("a", "Home", 1, 64, -2, "minecraft:overworld", 0, true));
        store.add(WORLD, waypoint("b", "Mine", 5, 12, 5, "minecraft:overworld", 0, true));

        assertTrue(store.update(WORLD, store.find(WORLD, "a").withVisible(false)));
        assertTrue(store.remove(WORLD, "b"));
        assertFalse(store.remove(WORLD, "b"));
        assertFalse(store.update(SERVER, waypoint("a", "Home", 0, 0, 0, "minecraft:overworld", 0, true)));

        WaypointStore reloaded = new WaypointStore(file());
        assertEquals(1, reloaded.waypoints(WORLD).size());
        assertFalse(reloaded.find(WORLD, "a").visible());
        assertNull(reloaded.find(WORLD, "b"));
    }

    @Test
    void removingTheLastWaypointDropsTheWorldFromTheFile() throws IOException {
        WaypointStore store = new WaypointStore(file());
        store.add(SERVER, waypoint("a", "Spawn", 0, 70, 0, "minecraft:overworld", 0, true));
        store.remove(SERVER, "a");

        assertFalse(read().contains(SERVER));
    }

    @Test
    void aFullListRefusesMore() {
        WaypointStore store = new WaypointStore(file());
        for (int i = 0; i < WaypointStore.MAX_PER_WORLD; i++) {
            store.add(WORLD, waypoint("w" + i, "Spot " + i, i, 64, 0, "minecraft:overworld", 0, true));
            store.add(SERVER, waypoint("s" + i, "Spot " + i, i, 64, 0, "minecraft:overworld", 0, true));
        }

        assertTrue(store.isFull(WORLD));
        IllegalArgumentException world = assertThrows(IllegalArgumentException.class,
                () -> store.add(WORLD, waypoint("x", "One more", 0, 0, 0, "minecraft:overworld", 0, true)));
        assertEquals("This world already has 256 waypoints", world.getMessage());
        IllegalArgumentException server = assertThrows(IllegalArgumentException.class,
                () -> store.add(SERVER, waypoint("x", "One more", 0, 0, 0, "minecraft:overworld", 0, true)));
        assertEquals("This server already has 256 waypoints", server.getMessage());
    }

    @Test
    void damagedEntriesAreSkippedAndTheFileIsKeptAside() throws IOException {
        String text = "{\"version\": 1, \"worlds\": {\"" + WORLD + "\": ["
                + "{\"id\": \"a\", \"name\": \"Home\", \"x\": 1, \"y\": 64, \"z\": 2,"
                + " \"dimension\": \"minecraft:overworld\", \"color\": -1},"
                + "{\"id\": \"b\", \"name\": \"\", \"x\": 1, \"y\": 64, \"z\": 2,"
                + " \"dimension\": \"minecraft:overworld\", \"color\": -1},"
                + "{\"id\": \"c\"}], \"" + SERVER + "\": 5}}";
        Files.write(file(), text.getBytes(StandardCharsets.UTF_8));

        WaypointStore store = new WaypointStore(file());
        List<Waypoint> loaded = store.waypoints(WORLD);

        assertEquals(1, loaded.size());
        assertTrue(loaded.get(0).visible());
        assertEquals(1, keptCopies().size());
        assertEquals(text, new String(Files.readAllBytes(keptCopies().get(0)), StandardCharsets.UTF_8));

        store.add(WORLD, waypoint("d", "Mine", 0, 12, 0, "minecraft:overworld", 0, true));
        assertEquals(2, new WaypointStore(file()).waypoints(WORLD).size());
    }

    @Test
    void anUnparsableFileStartsEmptyAndIsKeptAside() throws IOException {
        Files.write(file(), "{not json".getBytes(StandardCharsets.UTF_8));

        WaypointStore store = new WaypointStore(file());

        assertTrue(store.waypoints(WORLD).isEmpty());
        assertEquals(1, keptCopies().size());
    }

    @Test
    void aFileThatCannotBeReadIsNeverWrittenOver() throws IOException {
        Files.createDirectory(file());

        WaypointStore store = new WaypointStore(file());
        store.add(WORLD, waypoint("a", "Home", 1, 64, -2, "minecraft:overworld", 0, true));

        assertEquals("Could not save waypoints; see the log.", store.saveError());
        assertTrue(Files.isDirectory(file()));
    }

    private Path file() {
        return dir.resolve("waypoints.json");
    }

    private String read() throws IOException {
        return new String(Files.readAllBytes(file()), StandardCharsets.UTF_8);
    }

    private List<Path> keptCopies() throws IOException {
        List<Path> copies = new ArrayList<Path>();
        try (DirectoryStream<Path> files = Files.newDirectoryStream(dir, "waypoints.json.invalid-*")) {
            for (Path copy : files) {
                copies.add(copy);
            }
        }
        return copies;
    }

    private static Waypoint waypoint(String id, String name, int x, int y, int z, String dimension, int color,
                                     boolean visible) {
        return new Waypoint(id, name, x, y, z, dimension, color, visible);
    }
}
