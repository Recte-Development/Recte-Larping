package cc.recte.module.impl;

import cc.recte.Recte;
import cc.recte.event.KeyEvent;
import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.camera.CameraFrame;
import cc.recte.module.impl.camera.CameraView;
import cc.recte.module.impl.camera.Coordinates;
import cc.recte.module.impl.camera.Waypoint;
import cc.recte.module.impl.camera.WaypointMarkers;
import cc.recte.module.impl.camera.WaypointNotice;
import cc.recte.module.impl.camera.WaypointStore;
import cc.recte.platform.FontRole;
import cc.recte.platform.Fonts;
import cc.recte.platform.Keys;
import cc.recte.platform.PlayerView;
import cc.recte.platform.Renderer;
import cc.recte.platform.Services;
import cc.recte.setting.ActionSetting;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ColorSetting;
import cc.recte.setting.KeySetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;
import cc.recte.setting.Setting;
import cc.recte.setting.TextSetting;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * The player's own saved spots, one list per singleplayer world and per server, kept in
 * {@code config/recte/waypoints.json}. Each shows as a beam drawn over the terrain, as the reference does, with a
 * box while near, an on-screen label with its distance, and an optional tracer. Waypoints are added and edited from
 * the settings, which mirror the reference's editor, or added where the player stands with the Add Waypoint Key.
 * The version's world-render hook calls {@link #renderWorld} once a frame; the labels use that frame's camera.
 */
public final class Waypoints extends Module {
    private static final int[] DEFAULT_COLORS = {
            0xFF7CC4FF, 0xFFFF8A8A, 0xFF8FE3BE, 0xFFFFC857, 0xFFBE83FF, 0xFFFF9F68, 0xFFF4F4F5};
    private static final String NONE = "None";
    private static final int MAX_POSITION_TEXT = 40;
    private static final int LABEL_TEXT = 0xFFFFFFFF;
    private static final int DISTANCE_TEXT = 0xFFD8D8D8;
    private static final int LABEL_BACKGROUND = 0x40000000;
    /** With beams on, labels start this far right of the beam, so it stays in view. */
    private static final float BEAM_LABEL_OFFSET = 5;
    private static Waypoints instance;

    private final TextSetting newName = add(new TextSetting("New Name",
            "Name for the new waypoint; leave it blank for a numbered one", "", Waypoint.MAX_NAME));
    private final TextSetting newPosition = add(new TextSetting("New Position",
            "Coordinates as X Y Z or X Z, ~ for relative; leave it blank to use your position", "",
            MAX_POSITION_TEXT));
    private final ColorSetting newColor = add(new ColorSetting("New Color",
            "Color of this waypoint's beam and label", DEFAULT_COLORS[0]));
    private final ActionSetting addWaypoint = add(new ActionSetting("Add waypoint",
            "Save a waypoint with these details", this::addFromForm));
    private final ModeSetting selected = add(new ModeSetting("Selected",
            "Pick a saved waypoint to change or delete it", NONE, NONE));
    private final TextSetting editName = add(new TextSetting("Edit Name", "The waypoint's name", "",
            Waypoint.MAX_NAME));
    private final TextSetting editPosition = add(new TextSetting("Edit Position",
            "Coordinates as X Y Z or X Z, ~ for relative to where the waypoint is", "", MAX_POSITION_TEXT));
    private final ColorSetting editColor = add(new ColorSetting("Edit Color",
            "Color of this waypoint's beam and label", DEFAULT_COLORS[0]));
    private final BooleanSetting editVisible = add(new BooleanSetting("Edit Visible",
            "Show this waypoint's beam and label", true));
    private final ActionSetting save = add(new ActionSetting("Save", "Keep the new name, position and color",
            this::saveSelection));
    private final ActionSetting useMyPosition = add(new ActionSetting("Use my position",
            "Fill in the coordinates you stand at", this::fillPlayerPosition));
    private final ActionSetting delete = add(new ActionSetting("Delete",
            "Remove this waypoint; asks once more first", () -> this.confirmingDelete = true));
    private final ActionSetting confirmDelete = add(new ActionSetting("Confirm delete",
            "Remove this waypoint for good", this::deleteSelection));
    private final BooleanSetting beams = add(new BooleanSetting("Beams",
            "Draw a vertical beam at each waypoint, visible through walls", true));
    private final BooleanSetting tracers = add(new BooleanSetting("Tracers",
            "Draw a line from your view to each waypoint", false));
    private final BooleanSetting labels = add(new BooleanSetting("Labels", "Show each waypoint's name on screen",
            true));
    private final BooleanSetting showDistance = add(new BooleanSetting("Distance",
            "Show how far away each waypoint is", true));
    private final NumberSetting labelScale = add(new NumberSetting("Label Scale", "Size of the on-screen labels",
            1, 0.5, 2, 0.1));
    private final KeySetting addKey = add(new KeySetting("Add Waypoint Key",
            "Press in game to add a waypoint where you stand", Keys.NONE));

    private final WaypointNotice notice = new WaypointNotice();
    private final Consumer<KeyEvent> addKeyListener = this::onKey;
    private final Map<String, String> idsByOption = new HashMap<String, String>();
    private WaypointStore store;
    private Object lastLevel;
    private String worldKey;
    // The camera and waypoints of the last world pass, for this frame's labels; inView is null once they are drawn.
    private CameraFrame frame;
    private List<Waypoint> inView;
    private String message = "";
    /** The default color last put in the form, to tell whether the player has picked their own since. */
    private int suggestedColor = DEFAULT_COLORS[0];
    private boolean confirmingDelete;
    private boolean loadingSelection;

    public Waypoints() {
        super("Waypoints", "Save spots and see them marked in the world", Category.VISUALS);
        newName.displayAs("Name (optional)");
        newPosition.displayAs("X Y Z");
        newColor.displayAs("Color");
        editName.displayAs("Name");
        editPosition.displayAs("X Y Z");
        editColor.displayAs("Color");
        editVisible.displayAs("Visible");
        for (Setting<?> setting : new Setting<?>[] {newName, newPosition, newColor, addWaypoint, selected}) {
            setting.visibleWhen(() -> worldKey() != null);
        }
        for (Setting<?> setting : new Setting<?>[] {editName, editPosition, editColor, editVisible, save,
                useMyPosition}) {
            setting.visibleWhen(() -> selection() != null);
        }
        delete.visibleWhen(() -> !confirmingDelete && selection() != null);
        confirmDelete.visibleWhen(() -> confirmingDelete && selection() != null);
        showDistance.visibleWhen(labels::isOn);
        labelScale.visibleWhen(labels::isOn);
        selected.onChange(this::loadSelection);
        editVisible.onChange(this::applyVisibility);
        instance = this;
    }

    /** The module while it is enabled, otherwise null, also before {@code Recte.init}. */
    public static Waypoints active() {
        Waypoints waypoints = instance;
        return waypoints != null && waypoints.isEnabled() ? waypoints : null;
    }

    @Override
    protected void onEnable() {
        Recte.events().subscribe(KeyEvent.class, addKeyListener);
    }

    @Override
    protected void onDisable() {
        Recte.events().unsubscribe(KeyEvent.class, addKeyListener);
        inView = null;
    }

    @Override
    public String status() {
        if (worldKey() == null) {
            return "Join a world or server to set waypoints. Each one keeps its own list.";
        }
        if (!message.isEmpty()) {
            return message;
        }
        Waypoint selection = selection();
        return selection != null ? describe(selection) : store().saveError();
    }

    /**
     * Emits this frame's beams, boxes and tracers to the sink, and keeps the camera for the labels, so the caller
     * must leave it unchanged until the HUD has been drawn.
     */
    public void renderWorld(CameraFrame camera, WaypointMarkers.Sink sink) {
        frame = camera;
        String world = worldKey();
        if (world == null) {
            inView = null;
            return;
        }
        inView = WaypointMarkers.inView(store().waypoints(world), Recte.platform().player().dimension(), frame);
        if (beams.isOn() || tracers.isOn()) {
            WaypointMarkers.emit(inView, frame, beams.isOn(), tracers.isOn(), sink);
        }
    }

    @Override
    public void onHudRender(Renderer renderer, float partialTicks, int width, int height) {
        Fonts fonts = Recte.platform().fonts();
        List<Waypoint> shown = inView;
        inView = null;
        if (labels.isOn() && shown != null) {
            List<float[]> placed = new ArrayList<float[]>();
            float[] point = new float[2];
            for (Waypoint waypoint : shown) {
                double x = waypoint.x() + 0.5;
                double y = waypoint.y() + 1.5;
                double z = waypoint.z() + 0.5;
                double distance = frame.distance(x, y, z);
                double scale = Coordinates.distanceScale(distance);
                if (frame.project(Coordinates.lerp(frame.cameraX, x, scale), Coordinates.lerp(frame.cameraY, y, scale),
                        Coordinates.lerp(frame.cameraZ, z, scale), width, height, point)) {
                    drawLabel(renderer, fonts, waypoint, point[0], point[1], distance, placed);
                }
            }
        }
        notice.render(renderer, fonts, width, System.nanoTime());
    }

    private void drawLabel(Renderer renderer, Fonts fonts, Waypoint waypoint, float x, float y, double distance,
                           List<float[]> placed) {
        String name = waypoint.name();
        String distanceText = showDistance.isOn() ? " " + Coordinates.formatDistance(distance) : "";
        float nameWidth = fonts.width(FontRole.MINECRAFT, name);
        float textWidth = nameWidth + fonts.width(FontRole.MINECRAFT, distanceText);
        float scale = labelScale.floatValue();
        float halfWidth = (textWidth + 2) * scale / 2;
        float halfHeight = 5.5f * scale;
        float centerX = beams.isOn() ? x + BEAM_LABEL_OFFSET + halfWidth : x;
        float centerY = Coordinates.placeLabel(placed, centerX, y, halfWidth, halfHeight);
        float guiScale = Recte.platform().guiScale();
        renderer.pushTransform();
        // On whole framebuffer pixels, so the game font stays crisp.
        renderer.translate(Math.round((centerX - halfWidth) * guiScale) / guiScale,
                Math.round((centerY - halfHeight) * guiScale) / guiScale);
        renderer.scale(scale, scale);
        renderer.rect(0, 0, textWidth + 2, 11, LABEL_BACKGROUND);
        renderer.text(FontRole.MINECRAFT, name, 1, 1, LABEL_TEXT, true);
        if (!distanceText.isEmpty()) {
            renderer.text(FontRole.MINECRAFT, distanceText, 1 + nameWidth, 1, DISTANCE_TEXT, true);
        }
        renderer.popTransform();
    }

    /**
     * Adds a waypoint in the player's dimension. A blank name picks "Waypoint N"; blank coordinates are the player's
     * block. Returns an empty string, or what went wrong for the player.
     */
    public String addWaypoint(String name, String position, int color) {
        String world = worldKey();
        if (world == null) {
            return "Join a world first";
        }
        PlayerView player = Recte.platform().player();
        try {
            Coordinates.BlockPos block = Coordinates.parse(position, playerBlock(player));
            String clean = Waypoint.cleanName(name);
            store().add(world, new Waypoint(UUID.randomUUID().toString(),
                    clean.isEmpty() ? Waypoint.defaultName(store().waypoints(world)) : clean, block.x, block.y,
                    block.z, player.dimension(), color, true));
        } catch (IllegalArgumentException e) {
            return e.getMessage();
        }
        refreshSelector();
        return store().saveError();
    }

    /** Renames, moves and recolors a waypoint of this world; returns an empty string or what went wrong. */
    public String editWaypoint(String id, String name, String position, int color) {
        String world = worldKey();
        Waypoint waypoint = world == null ? null : store().find(world, id);
        if (waypoint == null) {
            return "That waypoint no longer exists";
        }
        String clean = Waypoint.cleanName(name);
        if (clean.isEmpty()) {
            return "Enter a name";
        }
        try {
            store().update(world, waypoint.edited(clean, Coordinates.parse(position, waypoint.position()), color));
        } catch (IllegalArgumentException e) {
            return e.getMessage();
        }
        refreshSelector();
        return store().saveError();
    }

    public void setWaypointVisible(String id, boolean visible) {
        String world = worldKey();
        Waypoint waypoint = world == null ? null : store().find(world, id);
        if (waypoint != null) {
            store().update(world, waypoint.withVisible(visible));
        }
    }

    public void deleteWaypoint(String id) {
        String world = worldKey();
        if (world != null && store().remove(world, id)) {
            refreshSelector();
            suggestColor(false);
        }
    }

    /** The coordinates, then the distance from the player or, for another dimension, the dimension's name. */
    public String describe(Waypoint waypoint) {
        String coordinates = Coordinates.format(waypoint.position());
        PlayerView player = Recte.platform().player();
        if (player == null) {
            return coordinates;
        }
        if (!waypoint.dimension().equals(player.dimension())) {
            return coordinates + "  ·  " + Waypoint.dimensionLabel(waypoint.dimension());
        }
        double dx = player.x() - (waypoint.x() + 0.5);
        double dy = player.y() - (waypoint.y() + 0.5);
        double dz = player.z() - (waypoint.z() + 0.5);
        return coordinates + "  ·  " + Coordinates.formatDistance(Math.sqrt(dx * dx + dy * dy + dz * dz));
    }

    /** The default color the next waypoint of this world gets. */
    public int nextColor() {
        String world = worldKey();
        int count = world == null ? 0 : store().waypoints(world).size();
        return DEFAULT_COLORS[count % DEFAULT_COLORS.length];
    }

    private void onKey(KeyEvent event) {
        if (!event.isPressed() || event.key() != addKey.key()) {
            return;
        }
        String world = worldKey();
        int before = world == null ? 0 : store().waypoints(world).size();
        String problem = addWaypoint("", "", nextColor());
        long now = System.nanoTime();
        if (!problem.isEmpty()) {
            notice.show("Waypoints", problem, true, now);
            return;
        }
        List<Waypoint> after = store().waypoints(world);
        if (after.size() > before) {
            notice.show("Waypoint added", after.get(after.size() - 1).name(), false, now);
            suggestColor(false);
        }
    }

    private void addFromForm() {
        String problem = addWaypoint(newName.get(), newPosition.get(), newColor.argb());
        if (!problem.isEmpty()) {
            message = problem;
            return;
        }
        newName.set("");
        newPosition.set("");
        suggestColor(true);
        message = isEnabled() ? "Waypoint added." : "Waypoint added. Turn the module on to see it.";
    }

    /** Puts the next default color in the form, unless the player picked their own there and it is not forced. */
    private void suggestColor(boolean force) {
        if (force || newColor.argb() == suggestedColor) {
            suggestedColor = nextColor();
            newColor.set(suggestedColor);
        }
    }

    private void saveSelection() {
        Waypoint selection = selection();
        if (selection == null) {
            return;
        }
        confirmingDelete = false;
        message = editWaypoint(selection.id(), editName.get(), editPosition.get(), editColor.argb());
        if (message.isEmpty()) {
            selected.set(NONE);
        }
    }

    private void fillPlayerPosition() {
        PlayerView player = Recte.platform().player();
        if (player != null) {
            editPosition.set(Coordinates.format(playerBlock(player)));
            message = "";
        }
    }

    private void deleteSelection() {
        Waypoint selection = selection();
        confirmingDelete = false;
        if (selection != null) {
            selected.set(NONE);
            deleteWaypoint(selection.id());
        }
    }

    /** Fills the edit fields from the newly selected waypoint, and forgets the last message and delete click. */
    private void loadSelection() {
        confirmingDelete = false;
        message = "";
        Waypoint selection = selection();
        if (selection == null) {
            return;
        }
        loadingSelection = true;
        try {
            editName.set(selection.name());
            editPosition.set(Coordinates.format(selection.position()));
            editColor.set(selection.color());
            editVisible.set(selection.visible());
        } finally {
            loadingSelection = false;
        }
    }

    /** The Visible switch acts at once, as the switch on the reference's waypoint rows does. */
    private void applyVisibility() {
        Waypoint selection = selection();
        if (!loadingSelection && selection != null) {
            setWaypointVisible(selection.id(), editVisible.isOn());
        }
    }

    /** The waypoint picked in the Selected list, or null for none or outside a world. */
    private Waypoint selection() {
        String world = worldKey();
        String id = idsByOption.get(selected.get());
        return world == null || id == null ? null : store().find(world, id);
    }

    /**
     * The store key of the world being played, "world:<folder>" or "server:<address>", or null outside a world.
     * A changed level, also a dimension change, refreshes the Selected list; a changed key also clears the editor.
     */
    private String worldKey() {
        CameraView view = Services.get(CameraView.class);
        Object level = view.player() == null ? null : view.level();
        if (level == lastLevel) {
            return worldKey;
        }
        lastLevel = level;
        String folder = level == null ? null : view.singleplayerWorld();
        String key = level == null ? null : folder != null ? WaypointStore.worldKey(folder)
                : WaypointStore.serverKey(Recte.platform().player().serverAddress());
        boolean changed = key == null ? worldKey != null : !key.equals(worldKey);
        worldKey = key;
        refreshSelector();
        if (changed) {
            selected.displayAs(folder == null ? "Saved on this server" : "Saved in this world");
            selected.set(NONE);
            suggestColor(true);
            message = "";
        }
        return worldKey;
    }

    /**
     * Lists this world's waypoints in the Selected setting by name and coordinates, with the dimension for those in
     * another one. The selector shows options as they are, so the options are those texts, made unique.
     */
    private void refreshSelector() {
        idsByOption.clear();
        List<String> options = new ArrayList<String>();
        options.add(NONE);
        if (worldKey != null) {
            String dimension = Recte.platform().player().dimension();
            for (Waypoint waypoint : store().waypoints(worldKey)) {
                String text = waypoint.name() + "  ·  " + Coordinates.format(waypoint.position());
                if (!waypoint.dimension().equals(dimension)) {
                    text += "  ·  " + Waypoint.dimensionLabel(waypoint.dimension());
                }
                String option = text;
                for (int copy = 2; options.contains(option); copy++) {
                    option = text + " (" + copy + ")";
                }
                options.add(option);
                idsByOption.put(option, waypoint.id());
            }
        }
        selected.setOptions(options);
    }

    private WaypointStore store() {
        if (store == null) {
            store = new WaypointStore(Recte.platform().configDir().resolve("waypoints.json"));
        }
        return store;
    }

    private static Coordinates.BlockPos playerBlock(PlayerView player) {
        return Coordinates.BlockPos.containing(player.x(), player.y(), player.z());
    }
}
