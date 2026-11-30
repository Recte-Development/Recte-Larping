package cc.recte.module.impl;

import cc.recte.gui.anim.Animation;
import cc.recte.gui.anim.Easing;
import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Animates vanilla menus and the camera: container entrances, hovered items, the player list, new chat lines and
 * typed chat, field of view changes, perspective switches and newly visible chunks. Version hooks call
 * {@link #active()} and leave vanilla alone while it is null. Perspectives are 0 first person, 1 third person
 * back, 2 third person front, as legacy options number them and modern camera types are ordered.
 */
public final class GuiAnimation extends Module {
    public static final int FIRST_PERSON = 0;
    private static final int PLAYER_LIST_IN_MS = 240;
    private static final int PLAYER_LIST_OUT_MS = 190;
    private static final int PERSPECTIVE_MS = 320;
    /** Chat lines ease in over this many ticks. */
    private static final float CHAT_ENTRY_TICKS = 9;
    private static final float CHAT_SLIDE = 8;
    private static GuiAnimation instance;

    private final BooleanSetting playerList = add(new BooleanSetting("Player List", "Slide the player list in and out",
            true));
    private final BooleanSetting inventory = add(new BooleanSetting("Inventory",
            "Animate container entrances with aligned input", true));
    private final BooleanSetting cameraZoom = add(new BooleanSetting("Camera Zoom",
            "Smooth changes in camera field of view", false));
    private final BooleanSetting nativeChunks = add(new BooleanSetting("Chunk Update",
            "Keep vanilla chunk appearance; turn off to animate newly visible chunks", true));
    private final BooleanSetting perspectiveChange = add(new BooleanSetting("Perspective Change",
            "Ease camera distance when switching perspective", false));
    private final BooleanSetting chat = add(new BooleanSetting("Chat Messages",
            "Ease received chat, typed chat and client search text into view", true));
    private final BooleanSetting items = add(new BooleanSetting("Items", "Animate hovered inventory items", true));
    private final ModeSetting chunkCurve = add(new ModeSetting("Chunk Animation", "Curve for chunk appearance",
            "Quart", "Quart", "Circ", "Sine", "Cubic"));
    private final NumberSetting duration = add(new NumberSetting("Speed", "Inventory and chunk entrance duration",
            0.6, 0.2, 1.0, 0.1).suffix(" s"));

    private final Animation playerListShown = new Animation(0.0);
    private final Animation perspectiveDistance = new Animation(0.0);
    // Weak keys: a slot's entry goes with its screen.
    private final Map<Object, SlotScale> slotScales = new WeakHashMap<Object, SlotScale>();
    private int lastPerspective = -1;
    private float smoothedFov = Float.NaN;
    private long lastFovNanos;

    public GuiAnimation() {
        super("GUI Animation", "Adds animations to menus, chat, camera changes and chunks loading in",
                Category.COSMETICS);
        nativeChunks.displayAs("Native Chunks");
        duration.displayAs("Duration");
        chunkCurve.visibleWhen(() -> !nativeChunks.isOn());
        duration.visibleWhen(() -> !nativeChunks.isOn() || inventory.isOn());
        instance = this;
    }

    /** The module while it is enabled, otherwise null, also before {@code Recte.init}. */
    public static GuiAnimation active() {
        GuiAnimation animation = instance;
        return animation != null && animation.isEnabled() ? animation : null;
    }

    @Override
    protected void onDisable() {
        playerListShown.snap(0.0);
        perspectiveDistance.snap(0.0);
        slotScales.clear();
        lastPerspective = -1;
        smoothedFov = Float.NaN;
        lastFovNanos = 0;
    }

    public boolean animatesPlayerList() {
        return playerList.isOn();
    }

    /** How far the player list has slid into view, from 0 to 1, given whether its key is held. */
    public float playerListProgress(boolean keyDown) {
        double shown = playerListShown.animateTo(keyDown ? 1.0 : 0.0, keyDown ? PLAYER_LIST_IN_MS : PLAYER_LIST_OUT_MS);
        return (float) Math.max(0.0, Math.min(1.0, shown));
    }

    public boolean animatesContainers() {
        return inventory.isOn();
    }

    /** The scale a container screen opened at {@code openedNanos} is drawn at: it grows from 86% with an overshoot. */
    public float containerScale(long openedNanos, long nowNanos) {
        double t = (nowNanos - openedNanos) / (durationMillis() * 1_000_000.0);
        return (float) (0.86 + 0.14 * Easing.BACK_OUT.apply(t));
    }

    /** The coordinate that lands on {@code value} once drawing is scaled by {@code scale} around {@code center}. */
    public static double towardCenter(double value, double center, float scale) {
        return center + (value - center) / Math.max(0.01f, scale);
    }

    public boolean animatesItems() {
        return items.isOn();
    }

    /** The scale of a slot's item: it eases up to 112% while hovered and back down after. */
    public float slotScale(Object slot, boolean hovered, long nowNanos) {
        SlotScale last = slotScales.get(slot);
        float scale = last == null ? 1f : last.scale;
        double seconds = last == null ? 0.0 : Math.max(0.0, Math.min(0.1, (nowNanos - last.nanos) * 1.0E-9));
        float target = hovered ? 1.12f : 1f;
        float eased = (float) (scale + (target - scale) * (1.0 - Math.exp(-(hovered ? 6.5 : 5.0) * seconds)));
        slotScales.put(slot, new SlotScale(eased, nowNanos));
        return eased;
    }

    /** Received chat lines and typed chat ease in while the chat screen is closed, typed text while it is open. */
    public boolean animatesChat() {
        return chat.isOn();
    }

    /** How far a chat line that arrived {@code ageTicks} ago has eased in, from 0 to 1. */
    public static float chatEntry(float ageTicks) {
        return (float) Easing.CUBIC_OUT.apply(ageTicks / CHAT_ENTRY_TICKS);
    }

    /** Where a chat line at that entry progress is drawn, in GUI pixels from its place. */
    public static float chatSlide(float entry) {
        return -CHAT_SLIDE * (1f - entry);
    }

    /** True when perspective switches ease; SmoothCamera moves the camera itself, so it turns this off. */
    public boolean easesPerspective() {
        return perspectiveChange.isOn() && SmoothCamera.active() == null;
    }

    /**
     * The share of the third person distance the camera is at. Hooks call it with {@code thirdPerson} true while
     * placing a third person camera, and false in first person, where a value above 0 means the camera is still
     * coming back in. Switching between the two third person views zooms out again from the player.
     */
    public float perspectiveProgress(int perspective, boolean thirdPerson) {
        double target = thirdPerson ? 1.0 : 0.0;
        if (!easesPerspective()) {
            lastPerspective = perspective;
            perspectiveDistance.snap(target);
            return (float) target;
        }
        if (lastPerspective < 0) {
            perspectiveDistance.snap(target);
        } else if (lastPerspective != perspective && thirdPerson && lastPerspective != FIRST_PERSON) {
            perspectiveDistance.snap(0.0);
        }
        lastPerspective = perspective;
        return (float) perspectiveDistance.animateTo(target, PERSPECTIVE_MS);
    }

    /**
     * The view was switched for the player rather than with the perspective key, as 3D UI does around a menu: the
     * camera goes straight to the new perspective's distance instead of easing there.
     */
    public void skipPerspectiveEase(int perspective) {
        lastPerspective = perspective;
        perspectiveDistance.snap(perspective == FIRST_PERSON ? 0.0 : 1.0);
    }

    /** The field of view to draw the world with, smoothed toward vanilla's when Camera Zoom is on. */
    public float smoothFov(float fov, long nowNanos) {
        if (!cameraZoom.isOn()) {
            smoothedFov = Float.NaN;
            return fov;
        }
        if (Float.isNaN(smoothedFov)) {
            smoothedFov = fov;
        } else {
            double seconds = Math.max(0.0, Math.min(0.1, (nowNanos - lastFovNanos) * 1.0E-9));
            smoothedFov += (fov - smoothedFov) * (float) (1.0 - Math.exp(-12.0 * seconds));
        }
        lastFovNanos = nowNanos;
        return smoothedFov;
    }

    public boolean animatesChunks() {
        return !nativeChunks.isOn();
    }

    public long durationMillis() {
        return Math.round(duration.get() * 1000.0);
    }

    /** How visible a chunk section uploaded {@code ageMillis} ago is, from 0 to 1, along the chosen curve. */
    public float chunkVisibility(long ageMillis) {
        double t = Math.max(0.0, Math.min(1.0, ageMillis / (double) durationMillis()));
        if (chunkCurve.is("Circ")) {
            return (float) Math.sqrt(1.0 - (t - 1.0) * (t - 1.0));
        }
        if (chunkCurve.is("Sine")) {
            return (float) Math.sin(t * Math.PI / 2.0);
        }
        if (chunkCurve.is("Cubic")) {
            return (float) (1.0 - Math.pow(1.0 - t, 3.0));
        }
        return (float) (1.0 - Math.pow(1.0 - t, 4.0));
    }

    private static final class SlotScale {
        final float scale;
        final long nanos;

        SlotScale(float scale, long nanos) {
            this.scale = scale;
            this.nanos = nanos;
        }
    }
}
