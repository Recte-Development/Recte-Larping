package cc.recte.module.impl;

import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.misc.CameraSmoother;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;
import cc.recte.setting.Setting;

/**
 * Smooths the camera's position as it follows the player. Only the pivot moves: rotation, aiming and what the player
 * targets stay vanilla. Version hooks call {@link #active()} once a frame while the camera is set up.
 */
public final class SmoothCamera extends Module {
    // Farther than 16 blocks in one frame is a teleport or respawn, so the camera jumps there.
    private static final double JUMP_DISTANCE_SQUARED = 16 * 16;
    private static final double MAX_FRAME_SECONDS = 0.25;
    private static SmoothCamera instance;

    private final ModeSetting mode = add(new ModeSetting("Mode", "How the camera follows movement",
            "Default", "Default", "Smooth"));
    private final BooleanSetting firstPerson = add(new BooleanSetting("Enable First POV",
            "Also smooth camera movement in first person", false));
    private final BooleanSetting resetOnPerspective = add(new BooleanSetting("Reset On Perspective",
            "Reset smoothing when switching perspective", true));
    private final NumberSetting horizontalFactor = add(new NumberSetting("Horizontal Factor",
            "Higher values add more horizontal lag", 0.9, 0, 1, 0.01));
    private final NumberSetting verticalFactor = add(new NumberSetting("Vertical Factor",
            "Higher values add more vertical lag", 0.93, 0, 1, 0.01));
    private final NumberSetting horizontalSpeed = add(new NumberSetting("Smooth Horizontal Speed",
            "Horizontal follow speed in blocks per second", 2.2, 0.1, 10, 0.1));
    private final NumberSetting verticalSpeed = add(new NumberSetting("Smooth Vertical Speed",
            "Higher values make vertical movement catch up faster", 1.4, 0.1, 10, 0.1));

    private final CameraSmoother smoother = new CameraSmoother();
    private Object level;
    private Object entity;
    private Object perspective;
    private boolean following;
    private double lastX;
    private double lastY;
    private double lastZ;
    private long lastNanos;

    public SmoothCamera() {
        super("SmoothCamera", "Smooths out your camera as you move", Category.VISUALS);
        horizontalFactor.visibleWhen(() -> mode.is("Default"));
        verticalFactor.visibleWhen(() -> mode.is("Default"));
        horizontalSpeed.visibleWhen(() -> mode.is("Smooth"));
        verticalSpeed.visibleWhen(() -> mode.is("Smooth"));
        for (Setting<?> setting : settings()) {
            setting.onChange(this::reset);
        }
        instance = this;
    }

    /** The module while it is enabled, otherwise null, also before {@code Recte.init}. */
    public static SmoothCamera active() {
        SmoothCamera camera = instance;
        return camera != null && camera.isEnabled() ? camera : null;
    }

    @Override
    protected void onEnable() {
        reset();
    }

    @Override
    protected void onDisable() {
        reset();
    }

    /**
     * Moves the camera pivot toward this frame's eye position; read it from {@link #x()}, {@link #y()} and
     * {@link #z()}. Returns false without moving it in first person unless Enable First POV is on. The trail starts
     * over when the level, the camera entity or, with Reset On Perspective, the perspective changes, after a jump of
     * more than 16 blocks, and after a frame longer than a quarter second.
     */
    public boolean follow(Object level, Object entity, Object perspective, boolean firstPersonView,
                          double eyeX, double eyeY, double eyeZ) {
        if (firstPersonView && !firstPerson.isOn()) {
            reset();
            return false;
        }
        long now = System.nanoTime();
        double seconds = (now - lastNanos) * 1.0E-9;
        double dx = eyeX - lastX;
        double dy = eyeY - lastY;
        double dz = eyeZ - lastZ;
        boolean jumped = !following || level != this.level || entity != this.entity
                || resetOnPerspective.isOn() && !perspective.equals(this.perspective)
                || dx * dx + dy * dy + dz * dz > JUMP_DISTANCE_SQUARED || seconds > MAX_FRAME_SECONDS;
        this.level = level;
        this.entity = entity;
        this.perspective = perspective;
        following = true;
        lastX = eyeX;
        lastY = eyeY;
        lastZ = eyeZ;
        lastNanos = now;
        if (jumped) {
            smoother.clear();
        }
        smoother.advance(eyeX, eyeY, eyeZ, seconds, mode.is("Smooth"), horizontalFactor.get(), verticalFactor.get(),
                horizontalSpeed.get(), verticalSpeed.get());
        return true;
    }

    /** Forgets the trail, for frames where the camera is not smoothed. */
    public void reset() {
        smoother.clear();
        level = null;
        entity = null;
        perspective = null;
        following = false;
    }

    public double x() {
        return smoother.x();
    }

    public double y() {
        return smoother.y();
    }

    public double z() {
        return smoother.z();
    }
}
