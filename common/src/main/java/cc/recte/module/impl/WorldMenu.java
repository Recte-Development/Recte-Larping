package cc.recte.module.impl;

import cc.recte.gui.UiScreen;
import cc.recte.gui.anim.Animation;
import cc.recte.gui.render.Canvas;
import cc.recte.gui.render.Icons;
import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.guiworld.CameraFrame;
import cc.recte.module.impl.guiworld.Homography;
import cc.recte.module.impl.guiworld.PanelRenderer;
import cc.recte.module.impl.guiworld.Pose;
import cc.recte.module.impl.guiworld.WorldView;
import cc.recte.platform.Fonts;
import cc.recte.platform.Keys;
import cc.recte.platform.Renderer;
import cc.recte.platform.Services;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;
import cc.recte.theme.Colors;
import cc.recte.theme.Theme;

/**
 * Shows the click GUI on a panel in the world instead of as a screen, so the game keeps running and taking input.
 * The crosshair is the pointer: clicks and scrolling on the panel go to the GUI, keys go to it only while it takes
 * them (a focused text field or keybind), everything else plays as usual. A handle under the panel moves it and a
 * button beside the handle closes it, as does the click GUI key. Version hooks hand it the click GUI when it opens
 * in a world ({@link #claim}), draw it in the HUD stage ({@link #prepare}, {@link #draw}) and pass in-world input.
 */
public final class WorldMenu extends Module {
    private static final double MIN_DISTANCE = 0.5;
    private static final double MAX_DISTANCE = 16.0;
    private static final long VISIBILITY_CHECK_NANOS = 50_000_000L;
    private static final int VISIBILITY_MS = 160;
    private static final int HANDLE_HOVER_MS = 180;
    private static final int CLOSE_MS = Theme.OPEN_MS;
    // The handle and close button, in click GUI units below the GUI.
    private static final float HANDLE_WIDTH = 76;
    private static final float HANDLE_HEIGHT = 6;
    private static final float HANDLE_GAP = 9;
    private static final float HANDLE_PAD_X = 16;
    private static final float HANDLE_PAD_Y = 9;
    private static final float CLOSE_SIZE = 16;
    private static final float CLOSE_OFFSET = 22;
    private static final float CLOSE_PAD = 4;
    private static final int CLOSE_HOVER = 0xFFE5484D;
    private static final double OFF_PANEL = Homography.OFFSCREEN;
    private static WorldMenu instance;

    private final ModeSetting placement = add(new ModeSetting("Placement",
            "Pinned stays where you leave it and closes once you walk away; Follow moves along with you",
            "Pinned", "Pinned", "Follow"));
    private final NumberSetting closeDistance = add(new NumberSetting("Close Distance",
            "A pinned menu closes once you are this many blocks from it", 15, 4, 48, 1).suffix(" blocks"));
    private final NumberSetting menuHeight = add(new NumberSetting("Menu Height",
            "Share of your view the menu fills when it opens in front of you", 0.50, 0.30, 0.90, 0.01)
            .displayAsPercent());
    private final NumberSetting panelSize = add(new NumberSetting("Panel Size", "Height of the menu panel",
            1.5, 0.5, 4.0, 0.1).suffix(" blocks"));

    private final Animation visibility = new Animation(0.0);
    private final Animation handleHover = new Animation(0.0);
    private final Animation closeFade = new Animation(1.0);
    private WorldView world;
    private UiScreen screen;
    private int screenWidth;
    private int screenHeight;
    private boolean closing;
    private Pose pose;
    private Object level;
    private double[] lastCamera;
    /** What the GUI drew last frame, {left, top, right, bottom} in its GUI pixels; null before the first frame. */
    private float[] drawn;
    private double targetVisibility = 1.0;
    private long lastVisibilityCheck;
    private boolean cursorOnPanel;
    private double cursorX = OFF_PANEL;
    private double cursorY = OFF_PANEL;
    private int heldButtons;
    private double lastDragX;
    private double lastDragY;
    private Grab grab;
    /** The GUI took the last key pressed in the world, so it is taking typing. */
    private boolean typing;

    public WorldMenu() {
        this(null);
    }

    WorldMenu(WorldView world) {
        super("3D Click UI", "Opens the click GUI on a panel in the world so you can keep playing", Category.COSMETICS);
        addSearchAliases("World Menu");
        this.world = world;
        instance = this;
    }

    /** The module while it is enabled, otherwise null, also before {@code Recte.init}. */
    public static WorldMenu active() {
        WorldMenu menu = instance;
        return menu != null && menu.isEnabled() ? menu : null;
    }

    private WorldView world() {
        if (world == null) {
            world = Services.get(WorldView.class);
        }
        return world;
    }

    @Override
    protected void onDisable() {
        remove();
        visibility.snap(0.0);
    }

    /** True while a panel is up and taking input, whether or not the crosshair is on it. */
    public boolean hasOpenMenu() {
        return screen != null && !closing && world().isReady();
    }

    /**
     * Takes the click GUI as it opens in a world with no other screen open, or closes the panel when it is already
     * up, as pressing the click GUI key again does. Returns true when the version must not show the screen.
     */
    public boolean claim(UiScreen clickGui) {
        WorldView view = world();
        CameraFrame camera = view.camera();
        if (!view.isReady() || camera == null) {
            return false;
        }
        if (screen != null && !closing) {
            close();
            return true;
        }
        remove();
        screen = clickGui;
        screenWidth = view.guiWidth();
        screenHeight = view.guiHeight();
        screen.resize(screenWidth, screenHeight);
        place(view, camera);
        return true;
    }

    /** In front of the camera, as far as it takes for the window to fill Menu Height of the view. */
    private void place(WorldView view, CameraFrame camera) {
        double[] eye = camera.position();
        Pose atOneBlock = Pose.ahead(eye[0], eye[1], eye[2], camera.yaw(), camera.pitch(), 1.0);
        double window = windowHeight(screenWidth, screenHeight, view.guiScale());
        double[] onScreen = project(atOneBlock, camera, view).bounds(screenWidth / 2.0 - 1,
                (screenHeight - window) / 2.0, screenWidth / 2.0 + 1, (screenHeight + window) / 2.0);
        double share = onScreen[0] == OFF_PANEL ? 0.0
                : (onScreen[3] - onScreen[1]) / Math.max(1, screenHeight) * camera.fovScale();
        double distance = share > 0 ? clamp(share / menuHeight.get(), MIN_DISTANCE, MAX_DISTANCE) : 2.0;
        pose = Pose.ahead(eye[0], eye[1], eye[2], camera.yaw(), camera.pitch(), distance);
        level = view.level();
        lastCamera = eye;
        drawn = null;
        visibility.snap(1.0);
        targetVisibility = 1.0;
        lastVisibilityCheck = 0;
    }

    /**
     * Height of the click GUI's window in GUI pixels: it is laid out at most 408 units tall, 8 units from the
     * screen's edges, in units of 80% of GUI scale 2's pixels (GUI scale 1's on windows under 640 by 480).
     */
    static double windowHeight(int width, int height, int guiScale) {
        float unit = unitPixels(width, height, guiScale);
        int unitsHigh = (int) Math.ceil(height / unit);
        return Math.max(1, Math.min(408, unitsHigh - 16)) * unit;
    }

    /** GUI pixels per click GUI unit. */
    private static float unitPixels(int width, int height, int guiScale) {
        boolean large = width * guiScale >= 640 && height * guiScale >= 480;
        return (large ? 2f : 1f) * 0.8f / guiScale;
    }

    private double blocksPerPixel(WorldView view) {
        return panelSize.get() / Math.max(1.0, windowHeight(screenWidth, screenHeight, view.guiScale()));
    }

    private Homography project(Pose at, CameraFrame camera, WorldView view) {
        return at.projection(blocksPerPixel(view), screenWidth / 2.0, screenHeight / 2.0, camera.originX,
                camera.originY, camera.originZ, camera.viewProjection(), screenWidth, screenHeight);
    }

    /** The farthest a held panel may be pushed: a pinned one stays inside its close distance. */
    private double maxDistance() {
        return placement.is("Pinned") ? clamp(closeDistance.get() - 1.0, MIN_DISTANCE, MAX_DISTANCE) : MAX_DISTANCE;
    }

    /** Fades the panel out and lets the GUI go once it has. */
    public void close() {
        if (screen == null || closing) {
            return;
        }
        closing = true;
        typing = false;
        resetInput();
        closeFade.snap(1.0);
        closeFade.animateTo(0.0, CLOSE_MS);
    }

    private void remove() {
        UiScreen removed = screen;
        screen = null;
        closing = false;
        pose = null;
        level = null;
        lastCamera = null;
        drawn = null;
        typing = false;
        resetInput();
        if (removed != null) {
            removed.removed();
        }
    }

    private void resetInput() {
        heldButtons = 0;
        grab = null;
        cursorOnPanel = false;
    }

    @Override
    public void onTick() {
        if (screen == null || closing) {
            return;
        }
        WorldView view = world();
        CameraFrame camera = view.camera();
        if (!view.isReady() || camera == null || level != view.level()) {
            remove();
            return;
        }
        if (placement.is("Pinned") && grab == null) {
            double[] eye = camera.position();
            if (pose.distanceTo(eye[0], eye[1], eye[2]) >= closeDistance.get()) {
                close();
            }
        }
    }

    /**
     * Moves the panel for this frame and works out where the crosshair points on it. Returns what to draw, or
     * null when nothing shows: no panel, the HUD hidden, the panel behind the camera, off screen or hidden by
     * blocks.
     */
    public Frame prepare() {
        cursorOnPanel = false;
        if (screen == null) {
            return null;
        }
        WorldView view = world();
        CameraFrame camera = view.camera();
        if (!view.isReady() || camera == null || pose == null || level != view.level()) {
            remove();
            return null;
        }
        double fade = 1.0;
        if (closing) {
            if (closeFade.isDone()) {
                remove();
                return null;
            }
            fade = closeFade.value();
        }
        if (view.guiWidth() != screenWidth || view.guiHeight() != screenHeight) {
            screenWidth = view.guiWidth();
            screenHeight = view.guiHeight();
            screen.resize(screenWidth, screenHeight);
            drawn = null;
        }
        if (view.isHudHidden()) {
            return null;
        }
        double[] eye = camera.position();
        if (placement.is("Follow") && lastCamera != null && grab == null) {
            pose = pose.movedBy(eye[0] - lastCamera[0], eye[1] - lastCamera[1], eye[2] - lastCamera[2]);
        }
        lastCamera = eye;
        if (grab != null) {
            pose = Pose.holding(eye[0], eye[1], eye[2], camera.forward(), grab.distance, grab.right, grab.up);
        }
        if (!pose.facesViewerAt(eye[0], eye[1], eye[2])) {
            visibility.snap(0.0);
            return null;
        }
        Homography projection = project(pose, camera, view);
        float[] box = bounds(view);
        double[] onScreen = projection.bounds(0, 0, screenWidth, Math.max(screenHeight, box[3] + 24));
        if (onScreen[2] < 0 || onScreen[3] < 0 || onScreen[0] > screenWidth || onScreen[1] > screenHeight) {
            visibility.snap(0.0);
            return null;
        }
        long now = System.nanoTime();
        if (now - lastVisibilityCheck >= VISIBILITY_CHECK_NANOS) {
            lastVisibilityCheck = now;
            targetVisibility = visibleShare(view, eye, box);
        }
        double shown = visibility.animateTo(targetVisibility, VISIBILITY_MS) * fade;
        if (shown < 0.01) {
            return null;
        }
        double[] center = projection.inverse(screenWidth / 2.0, screenHeight / 2.0);
        boolean interactive = !closing && center[0] != OFF_PANEL;
        cursorOnPanel = interactive && shown > 0.5 && view.isWorldFocused() && contains(view, center[0], center[1])
                && !occluded(view, eye, center);
        if (cursorOnPanel) {
            cursorX = center[0];
            cursorY = center[1];
        }
        boolean held = interactive && heldButtons != 0;
        if (held && grab == null) {
            lastDragX = center[0];
            lastDragY = center[1];
        }
        boolean pointing = cursorOnPanel || held;
        return new Frame(projection, shown, pointing ? (float) center[0] : (float) OFF_PANEL,
                pointing ? (float) center[1] : (float) OFF_PANEL, screenWidth, screenHeight, view.guiScale());
    }

    /** Draws the GUI and the panel's controls through the target, under the frame's projection. */
    public void draw(Frame frame, Renderer target, Fonts fonts, PanelRenderer.Clipper clipper, float partialTicks) {
        UiScreen shown = screen;
        if (shown == null) {
            return;
        }
        PanelRenderer panel = new PanelRenderer(target, fonts, clipper, frame.width, frame.height, frame.opacity);
        shown.render(panel, frame.mouseX, frame.mouseY, partialTicks);
        float[] measured = panel.bounds();
        if (measured != null) {
            drawn = measured;
        }
        drawControls(new Canvas(panel, fonts), frame);
    }

    private void drawControls(Canvas canvas, Frame frame) {
        float unit = unitPixels(frame.width, frame.height, frame.guiScale);
        float[] box = drawn != null ? drawn : fallbackBounds(frame.width, frame.height, frame.guiScale);
        boolean grabbed = !closing && grab != null;
        boolean overHandle = grabbed || !closing && inHandle(frame.mouseX, frame.mouseY, box, unit);
        double hover = handleHover.animateTo(overHandle ? 1.0 : 0.0, HANDLE_HOVER_MS);
        float[] handle = handleRect(box, unit);
        float width = handle[2] + (float) (18.0 * hover) * unit;
        int color = grabbed ? Theme.ACCENT : Colors.withAlpha(Theme.TEXT, 0.34 + 0.42 * hover);
        canvas.roundedRect(handle[0] - (width - handle[2]) / 2f, handle[1], width, handle[3], handle[3] / 2f, color);
        float[] button = closeRect(box, unit);
        boolean overClose = !closing && grab == null && inClose(frame.mouseX, frame.mouseY, box, unit);
        canvas.roundedRect(button[0], button[1], button[2], button[3], button[2] / 2f,
                overClose ? CLOSE_HOVER : Colors.withAlpha(Theme.TEXT, 0.16));
        float inset = 3f * unit;
        Icons.cross(canvas, button[0] + inset, button[1] + inset, button[2] - 2 * inset,
                overClose ? 0xFFFFFFFF : Colors.withAlpha(Theme.TEXT, 0.8));
    }

    /** The GUI's drawn bounds, or until it has drawn, its window centered on screen. */
    private float[] bounds(WorldView view) {
        return drawn != null ? drawn : fallbackBounds(screenWidth, screenHeight, view.guiScale());
    }

    private static float[] fallbackBounds(int width, int height, int guiScale) {
        float window = (float) windowHeight(width, height, guiScale);
        return new float[]{width * 0.2f, (height - window) / 2f, width * 0.8f, (height + window) / 2f};
    }

    private static float[] handleRect(float[] box, float unit) {
        float width = HANDLE_WIDTH * unit;
        return new float[]{(box[0] + box[2] - width) / 2f, box[3] + HANDLE_GAP * unit, width, HANDLE_HEIGHT * unit};
    }

    private static float[] closeRect(float[] box, float unit) {
        float[] handle = handleRect(box, unit);
        float size = CLOSE_SIZE * unit;
        return new float[]{handle[0] + handle[2] + CLOSE_OFFSET * unit, handle[1] + handle[3] / 2f - size / 2f, size,
                size};
    }

    private static boolean inHandle(double x, double y, float[] box, float unit) {
        float[] handle = handleRect(box, unit);
        float padX = HANDLE_PAD_X * unit;
        float padY = HANDLE_PAD_Y * unit;
        return x >= handle[0] - padX && x < handle[0] + handle[2] + padX && y >= handle[1] - padY
                && y < handle[1] + handle[3] + padY;
    }

    private static boolean inClose(double x, double y, float[] box, float unit) {
        float[] button = closeRect(box, unit);
        float pad = CLOSE_PAD * unit;
        return x >= button[0] - pad && x < button[0] + button[2] + pad && y >= button[1] - pad
                && y < button[1] + button[3] + pad;
    }

    private boolean contains(WorldView view, double x, double y) {
        float[] box = bounds(view);
        float unit = unitPixels(screenWidth, screenHeight, view.guiScale());
        return x >= box[0] && x < box[2] && y >= box[1] && y < box[3] || inHandle(x, y, box, unit)
                || inClose(x, y, box, unit);
    }

    /** The world point under the panel's GUI pixel. */
    private double[] worldPoint(WorldView view, double x, double y) {
        double scale = blocksPerPixel(view);
        return pose.point((x - screenWidth / 2.0) * scale, (screenHeight / 2.0 - y) * scale);
    }

    /** True when the block or entity under the crosshair is nearer than the panel there, so the click is its. */
    private boolean occluded(WorldView view, double[] eye, double[] point) {
        double target = view.crosshairDistance();
        return !Double.isInfinite(target) && target < distance(eye, worldPoint(view, point[0], point[1]));
    }

    /** The share of five points across the GUI that the camera sees past blocks: the panel fades with it. */
    private double visibleShare(WorldView view, double[] eye, float[] box) {
        double centerX = (box[0] + box[2]) / 2.0;
        double centerY = (box[1] + box[3]) / 2.0;
        double spreadX = (box[2] - box[0]) * 0.4;
        double spreadY = (box[3] - box[1]) * 0.4;
        double[][] samples = {{centerX, centerY}, {centerX - spreadX, centerY - spreadY},
                {centerX + spreadX, centerY - spreadY}, {centerX - spreadX, centerY + spreadY},
                {centerX + spreadX, centerY + spreadY}};
        int clear = 0;
        for (double[] sample : samples) {
            double[] point = worldPoint(view, sample[0], sample[1]);
            if (view.clip(eye[0], eye[1], eye[2], point[0], point[1], point[2]) >= distance(eye, point) - 0.05) {
                clear++;
            }
        }
        return (double) clear / samples.length;
    }

    /**
     * A mouse button pressed or released in the world. Presses on the panel, and the releases that end them, are
     * the GUI's; a press elsewhere ends typing and plays as usual. Returns true when the game must not see it.
     */
    public boolean mouseButton(int button, boolean pressed) {
        int bit = 1 << Math.max(0, Math.min(30, button));
        if (!pressed) {
            if ((heldButtons & bit) == 0) {
                return false;
            }
            heldButtons &= ~bit;
            if (button == 0) {
                grab = null;
            }
            if (screen != null && !closing) {
                screen.mouseReleased((float) lastDragX, (float) lastDragY, button);
            }
            return true;
        }
        WorldView view = world();
        if (screen == null || closing || !view.isReady() || !view.isWorldFocused()) {
            return false;
        }
        if (!cursorOnPanel) {
            if (typing) {
                stopTyping();
            }
            return false;
        }
        heldButtons |= bit;
        lastDragX = cursorX;
        lastDragY = cursorY;
        float[] box = bounds(view);
        float unit = unitPixels(screenWidth, screenHeight, view.guiScale());
        if (button == 0 && inClose(cursorX, cursorY, box, unit)) {
            close();
            return true;
        }
        if (button == 0 && inHandle(cursorX, cursorY, box, unit)) {
            grab(view);
            return true;
        }
        screen.mouseClicked((float) cursorX, (float) cursorY, button);
        return true;
    }

    private void grab(WorldView view) {
        CameraFrame camera = view.camera();
        if (camera == null) {
            return;
        }
        double scale = blocksPerPixel(view);
        double right = (cursorX - screenWidth / 2.0) * scale;
        double up = (screenHeight / 2.0 - cursorY) * scale;
        double held = distance(camera.position(), pose.point(right, up));
        grab = new Grab(clamp(held, MIN_DISTANCE, maxDistance()), right, up);
    }

    /** The scroll wheel in the world: it pushes a held panel away or pulls it in, or scrolls the GUI under it. */
    public boolean scroll(double amount) {
        WorldView view = world();
        if (screen == null || closing || !view.isReady() || !view.isWorldFocused()) {
            return false;
        }
        if (grab != null) {
            grab = new Grab(clamp(grab.distance * Math.pow(1.12, amount), MIN_DISTANCE, maxDistance()), grab.right,
                    grab.up);
            return true;
        }
        if (!cursorOnPanel) {
            return false;
        }
        screen.mouseScrolled((float) cursorX, (float) cursorY, (float) amount);
        return true;
    }

    /**
     * A key pressed in the world, also by key repeat. The GUI gets it first and keeps it if a focused field or
     * keybind takes it. Escape and the click GUI key are never its, so they pause the game and close the panel,
     * except that Escape ends typing while the GUI is taking it.
     */
    public boolean keyPressed(int key, int clickGuiKey) {
        WorldView view = world();
        if (screen == null || closing || !view.isReady() || !view.isWorldFocused()) {
            return false;
        }
        if (key == Keys.ESCAPE) {
            if (!typing) {
                return false;
            }
            stopTyping();
            return true;
        }
        if (key == clickGuiKey && clickGuiKey != Keys.NONE) {
            typing = false;
            return false;
        }
        typing = screen.keyPressed(key);
        return typing;
    }

    /** A character typed in the world: the GUI's while it took the key that typed it. */
    public boolean charTyped(char character) {
        if (screen == null || closing || !typing) {
            return false;
        }
        screen.charTyped(character);
        return true;
    }

    /** A click nowhere on the GUI blurs whatever field or keybind held the keyboard. */
    private void stopTyping() {
        typing = false;
        screen.mouseClicked((float) OFF_PANEL, (float) OFF_PANEL, 0);
        screen.mouseReleased((float) OFF_PANEL, (float) OFF_PANEL, 0);
    }

    private static double distance(double[] a, double[] b) {
        double dx = a[0] - b[0];
        double dy = a[1] - b[1];
        double dz = a[2] - b[2];
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    /** One frame of the panel: how its GUI plane lands on screen and how opaque it is drawn. */
    public static final class Frame {
        public final Homography projection;
        public final double opacity;
        final float mouseX;
        final float mouseY;
        final int width;
        final int height;
        final int guiScale;

        Frame(Homography projection, double opacity, float mouseX, float mouseY, int width, int height, int guiScale) {
            this.projection = projection;
            this.opacity = opacity;
            this.mouseX = mouseX;
            this.mouseY = mouseY;
            this.width = width;
            this.height = height;
            this.guiScale = guiScale;
        }
    }

    /** Where the panel is held from: how far along the view, and the held point's offset from the panel center. */
    private static final class Grab {
        final double distance;
        final double right;
        final double up;

        Grab(double distance, double right, double up) {
            this.distance = distance;
            this.right = right;
            this.up = up;
        }
    }
}
