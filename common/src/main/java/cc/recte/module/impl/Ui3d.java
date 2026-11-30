package cc.recte.module.impl;

import cc.recte.gui.anim.Animation;
import cc.recte.gui.anim.Easing;
import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.guiworld.Homography;
import cc.recte.module.impl.guiworld.Pose;
import cc.recte.module.impl.guiworld.WorldView;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;

/**
 * While the inventory (or any container) is open, moves the camera over a shoulder in third person and draws the
 * menu turned toward the middle of the view on the other side. Version hooks drive it in this order each frame:
 * {@link #updateCamera} before the camera is placed, {@link #cameraPose} once it is, then {@link #warp} for the
 * screen and {@link #lookTarget} for the player's model. Perspectives are numbered as in {@link GuiAnimation}.
 */
public final class Ui3d extends Module {
    public static final int THIRD_PERSON_BACK = 1;
    /** What {@link #updateCamera} returns when the perspective should stay as it is. */
    public static final int KEEP = -1;
    private static final double MENU_MARGIN = 8.0;
    /** The turned menu is seen from this many of its half widths away. */
    private static final double FOCAL_HALF_WIDTHS = 3.5;
    /** A camera nearer the eye than this, in blocks at the player's size, sees the head from inside. */
    private static final double HEAD_CLEARANCE = 0.45;
    private static final int BACKDROP_TOP = 0xC0101010;
    private static final int BACKDROP_BOTTOM = 0xD0101010;
    private static Ui3d instance;

    private final ModeSetting screens = add(new ModeSetting("Screens", "Which menus open in 3D",
            "Inventory", "Inventory", "All Containers"));
    private final ModeSetting side = add(new ModeSetting("Side",
            "Screen side for the menu; the camera moves over the opposite shoulder", "Right", "Right", "Left"));
    private final NumberSetting menuAngle = add(new NumberSetting("Menu Angle",
            "Degrees the menu turns toward the center of the view", 14, 0, 45, 1));
    private final NumberSetting menuScreenHeight = add(new NumberSetting("Menu Screen Height",
            "On-screen menu height, tabs included, as a share of the screen", 0.76, 0.30, 0.90, 0.01)
            .displayAsPercent());
    private final NumberSetting cameraDistance = add(new NumberSetting("Camera Distance",
            "Camera distance behind the player", 1.1, 0.6, 4.0, 0.1).suffix(" blocks"));
    private final NumberSetting cameraOffset = add(new NumberSetting("Camera Offset", "Sideways camera offset",
            0.5, 0.0, 1.5, 0.05).suffix(" blocks"));
    private final NumberSetting cameraHeight = add(new NumberSetting("Camera Height",
            "Camera height relative to the torso", 0.1, -0.6, 0.6, 0.05).suffix(" blocks"));
    private final NumberSetting cameraPitch = add(new NumberSetting("Camera Pitch",
            "Camera pitch in degrees; positive looks down", 3, -15, 40, 1));
    private final NumberSetting transitionMs = add(new NumberSetting("Transition", "Camera and menu transition",
            320, 0, 800, 10).suffix(" ms"));
    private final BooleanSetting dimBackground = add(new BooleanSetting("Dim Background",
            "Keep the vanilla darkened backdrop behind the menu", false));
    private final BooleanSetting showHud = add(new BooleanSetting("Show HUD",
            "Keep the hotbar and HUD visible while a 3D menu is open", true));
    private final ModeSetting playerFacing = add(new ModeSetting("Player Facing",
            "Where your player turns while a 3D menu is open: its own way, around to look at you, or by Player Turn. "
                    + "Only you see it", "Forward", "Forward", "Camera", "Custom"));
    private final NumberSetting playerTurn = add(new NumberSetting("Player Turn",
            "Degrees your player turns from its own facing; 180 faces the camera", 180, -180, 180, 5));

    private final Animation transition = new Animation(0.0);
    /** The perspective to go back to once the menu closes, or {@link #KEEP} while the view is not taken. */
    private int previousPerspective = KEEP;
    private boolean hidesPlayer;

    public Ui3d() {
        super("3D UI", "Over the shoulder third person with your inventory floating next to you in 3D",
                Category.COSMETICS);
        playerTurn.visibleWhen(() -> playerFacing.is("Custom"));
        instance = this;
    }

    /** The module while it is enabled, otherwise null, also before {@code Recte.init}. */
    public static Ui3d active() {
        Ui3d ui = instance;
        return ui != null && ui.isEnabled() ? ui : null;
    }

    /**
     * Hands the view back when the module is off; hooks call it every frame while {@link #active} is null, since
     * turning the module off cannot reach the game's options itself. Returns the perspective to switch to, or
     * {@link #KEEP}.
     */
    public static int releaseInactive(int perspective) {
        Ui3d ui = instance;
        if (ui == null || ui.isEnabled()) {
            return KEEP;
        }
        ui.transition.snap(0.0);
        return ui.release(perspective);
    }

    /** True for the screens the Screens option picks; {@code inventory} also covers the creative inventory. */
    public boolean appliesTo(boolean container, boolean inventory) {
        return container && (screens.is("All Containers") || inventory);
    }

    /** True once the view has been taken for a menu and until it is handed back. */
    public boolean isEngaged() {
        return previousPerspective != KEEP;
    }

    /** How far the camera and menu have moved toward the 3D view, from 0 to 1. */
    public double progress(boolean menuOpen) {
        double shown = transition.animateTo(menuOpen ? 1.0 : 0.0, transitionMs.intValue(), Easing.CUBIC_OUT);
        return Math.max(0.0, Math.min(1.0, shown));
    }

    /**
     * Takes the view to third person while a menu that {@link #appliesTo} is open and hands it back once the
     * camera has returned. {@code viewAvailable} is false for a dead, sleeping or spectating player. Pressing the
     * perspective key while the menu is open leaves the view to the player. Returns the perspective to switch to,
     * or {@link #KEEP}.
     */
    public int updateCamera(boolean viewAvailable, boolean menuOpen, int perspective) {
        if (!viewAvailable) {
            transition.snap(0.0);
            return release(perspective);
        }
        double shown = progress(menuOpen);
        if (shown <= 0.001 && !menuOpen) {
            return release(perspective);
        }
        if (previousPerspective == KEEP) {
            previousPerspective = perspective;
        } else if (perspective != THIRD_PERSON_BACK) {
            previousPerspective = KEEP;
            transition.snap(0.0);
            return KEEP;
        }
        return perspective == THIRD_PERSON_BACK ? KEEP : THIRD_PERSON_BACK;
    }

    private int release(int perspective) {
        if (previousPerspective == KEEP) {
            return KEEP;
        }
        int restore = perspective == THIRD_PERSON_BACK ? previousPerspective : KEEP;
        previousPerspective = KEEP;
        return restore;
    }

    /**
     * The camera on its way to the shoulder: from vanilla's camera (the eye, if the view was taken from first
     * person) toward a point behind and beside the torso that stops short of walls. {@code feet} and
     * {@code eyeHeight} are interpolated for the frame; {@code scale} is the player's size. Null while the view
     * is not taken.
     */
    public Pose cameraPose(boolean menuOpen, double[] camera, float startYaw, float startPitch, double[] feet,
                           double eyeHeight, double boxHeight, double scale, float viewYaw, WorldView world) {
        hidesPlayer = false;
        if (!isEngaged()) {
            return null;
        }
        // Even at the transition's first instant: vanilla's third person camera must not show for a frame.
        double shown = progress(menuOpen);
        double[] start = previousPerspective == GuiAnimation.FIRST_PERSON
                ? new double[]{feet[0], feet[1] + eyeHeight, feet[2]} : camera;
        double pitch = cameraPitch.get();
        double[] forward = Pose.forward(viewYaw, pitch);
        double yawRadians = Math.toRadians(viewYaw);
        double[] rightward = {-Math.cos(yawRadians), 0.0, -Math.sin(yawRadians)};
        double[] pivot = {feet[0], feet[1] + boxHeight * 0.6 + cameraHeight.get() * scale, feet[2]};
        double sideways = (side.is("Right") ? 1 : -1) * cameraOffset.get() * scale;
        double back = cameraDistance.get() * scale;
        double[] target = new double[3];
        for (int axis = 0; axis < 3; axis++) {
            target[axis] = pivot[axis] - forward[axis] * back + rightward[axis] * sideways;
        }
        double length = Math.sqrt(sq(target[0] - pivot[0]) + sq(target[1] - pivot[1]) + sq(target[2] - pivot[2]));
        double hit = world.clip(pivot[0], pivot[1], pivot[2], target[0], target[1], target[2]);
        if (hit < length && length > 1.0E-4) {
            // Stop a little short of the wall, so the near plane does not cut into it.
            double kept = Math.max(0.0, hit - 0.2) / length;
            for (int axis = 0; axis < 3; axis++) {
                target[axis] = pivot[axis] + (target[axis] - pivot[axis]) * kept;
            }
        }
        double t = shown;
        Pose pose = new Pose(start[0] + (target[0] - start[0]) * t, start[1] + (target[1] - start[1]) * t,
                start[2] + (target[2] - start[2]) * t, startYaw + wrapDegrees(viewYaw - startYaw) * t,
                startPitch + (pitch - startPitch) * t);
        hidesPlayer = pose.distanceTo(feet[0], feet[1] + eyeHeight, feet[2]) < HEAD_CLEARANCE * scale;
        return pose;
    }

    /**
     * True while the camera {@link #cameraPose} last placed is still inside the player's head, at the start of the
     * way out and the end of the way back: hooks leave the player's model out then, as first person does.
     */
    public boolean hidesPlayer() {
        return hidesPlayer;
    }

    /**
     * How the open menu's screen is drawn: turned by Menu Angle, scaled to Menu Screen Height and moved to its side,
     * all eased by the transition. {@code content} is what the screen drew last frame, or null to use the
     * container's own rectangle {@code container}; both are {left, top, right, bottom}. Null while the view is
     * not taken or the screen is not one the module handles.
     */
    public Homography warp(boolean menuOpen, double[] content, double[] container, double screenWidth,
                           double screenHeight) {
        if (!isEngaged() || !menuOpen) {
            return null;
        }
        double shown = progress(true);
        if (shown <= 0.001) {
            return null;
        }
        double[] box = content != null ? content : container;
        double centerX = (box[0] + box[2]) / 2.0;
        double centerY = (box[1] + box[3]) / 2.0;
        int direction = side.is("Right") ? 1 : -1;
        double angle = -direction * Math.toRadians(menuAngle.get());
        double focal = FOCAL_HALF_WIDTHS * Math.max(1.0, (box[2] - box[0]) / 2.0);
        double[] turned = Homography.turned(centerX, centerY, 0.0, 0.0, 1.0, angle, focal)
                .bounds(box[0], box[1], box[2], box[3]);
        double fitHeight = Math.min(menuScreenHeight.get() * screenHeight, screenHeight - 2 * MENU_MARGIN);
        double scale = Math.min(fitHeight / (turned[3] - turned[1]),
                (screenWidth * 0.5 - MENU_MARGIN) / (turned[2] - turned[0]));
        double anchorX = direction > 0 ? screenWidth * 0.71 : screenWidth * 0.29;
        double targetX = anchorX - scale * (turned[0] + turned[2]) / 2.0;
        targetX = direction > 0 ? Math.min(targetX, screenWidth - MENU_MARGIN - scale * turned[2])
                : Math.max(targetX, MENU_MARGIN - scale * turned[0]);
        double targetY = screenHeight / 2.0 - scale * (turned[1] + turned[3]) / 2.0;
        double eased = 1.0 + (scale - 1.0) * shown;
        return Homography.turned(centerX, centerY, centerX + (targetX - centerX) * shown,
                centerY + (targetY - centerY) * shown, eased, angle * shown, focal * eased);
    }

    /** Opacity of vanilla's darkened backdrop behind the menu: it fades out as the menu turns, unless kept. */
    public float backdropOpacity(boolean menuOpen) {
        return dimBackground.isOn() ? 1f : (float) (1.0 - progress(menuOpen));
    }

    public static int backdropTop(float opacity) {
        return withAlpha(BACKDROP_TOP, opacity);
    }

    public static int backdropBottom(float opacity) {
        return withAlpha(BACKDROP_BOTTOM, opacity);
    }

    private static int withAlpha(int argb, float opacity) {
        return Math.round((argb >>> 24) * opacity) << 24 | argb & 0xFFFFFF;
    }

    public boolean hidesHud(boolean menuOpen) {
        return !showHud.isOn() && isEngaged() && menuOpen;
    }

    /**
     * Where the local player turns while the menu is open: {yaw, pitch, weight}, pitch NaN to leave the head's
     * pitch alone, weight the share of the turn to apply. {@code eye} and {@code camera} are world positions for
     * the frame. Null when the player keeps its own facing.
     */
    public float[] lookTarget(boolean menuOpen, float viewYaw, double[] eye, double[] camera) {
        if (!isEngaged() || playerFacing.is("Forward")) {
            return null;
        }
        float weight = (float) progress(menuOpen);
        if (weight <= 0.001f) {
            return null;
        }
        if (playerFacing.is("Custom")) {
            return new float[]{viewYaw + playerTurn.floatValue(), Float.NaN, weight};
        }
        double dx = camera[0] - eye[0];
        double dy = camera[1] - eye[1];
        double dz = camera[2] - eye[2];
        return new float[]{(float) Math.toDegrees(Math.atan2(-dx, dz)),
                (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))), weight};
    }

    /** A yaw turned toward the look target's by its weight, the short way round. */
    public static float turnToward(float yaw, float[] target) {
        return yaw + wrapDegrees(target[0] - yaw) * target[2];
    }

    /** A pitch eased toward the look target's, or kept when the target leaves pitch alone. */
    public static float tiltToward(float pitch, float[] target) {
        return Float.isNaN(target[1]) ? pitch : pitch + (target[1] - pitch) * target[2];
    }

    public static float wrapDegrees(double degrees) {
        double wrapped = degrees % 360.0;
        if (wrapped >= 180.0) {
            wrapped -= 360.0;
        }
        if (wrapped < -180.0) {
            wrapped += 360.0;
        }
        return (float) wrapped;
    }

    private static double sq(double value) {
        return value * value;
    }
}
