package cc.recte.module.impl;

import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.world.MotionBlurShaders;
import cc.recte.module.impl.world.WorldShaders;
import cc.recte.platform.Services;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;

/**
 * Motion blur over the world and hand, before the GUI. Smooth streaks each pixel along the path the camera turned
 * through during a shutter interval; Classic blends every frame into a fading history. The hand stays sharp in both.
 * Versions track the camera through {@link #frame} and draw the pass it returns.
 */
public final class MotionBlur extends Module {
    /** A shutter at Strength 1 stays open this long, in seconds: one frame at 30 fps. */
    private static final float SHUTTER_SECONDS = 1 / 30f;
    /** Time constant of the angular velocity smoothing, in seconds. */
    private static final float SMOOTHING_SECONDS = 0.03f;
    /** Longer gaps between frames (pauses, loading) restart the tracking instead of streaking. */
    private static final float MAX_FRAME_SECONDS = 0.25f;
    /** Larger turns in one frame are teleports or respawns, not camera motion. */
    private static final float MAX_TURN_DEGREES = 60;
    /** Below this streak, in degrees of turn, Smooth draws nothing. */
    private static final float MIN_STREAK_DEGREES = 0.02f;

    private final ModeSetting mode = add(new ModeSetting("Mode",
            "Smooth follows camera turns; Classic blends recent frames", "Smooth", "Smooth", "Classic"));
    private final NumberSetting strength = add(new NumberSetting("Strength",
            "Shutter length; higher leaves longer streaks", 0.5, 0.1, 1, 0.05));
    private final ModeSetting quality = add(new ModeSetting("Quality",
            "Samples along each streak", "Medium", "Low", "Medium", "High"));
    private final NumberSetting maxLength = add(new NumberSetting("Max Length",
            "Longest streak as a percent of the screen", 12, 2, 25, 1));

    private boolean tracking;
    private boolean restarted;
    private Object view;
    private long lastNanos;
    private float lastYaw;
    private float lastPitch;
    private float yawSpeed;
    private float pitchSpeed;
    private float frameSeconds;

    public MotionBlur() {
        super("Motion Blur", "Adds motion blur when your camera moves", Category.COSMETICS);
        quality.visibleWhen(() -> mode.is("Smooth"));
        maxLength.visibleWhen(() -> mode.is("Smooth"));
    }

    @Override
    protected void onEnable() {
        reset();
    }

    @Override
    public String status() {
        return isEnabled() && !Services.get(WorldShaders.class).supported()
                ? "Off: this graphics driver cannot run shaders" : "";
    }

    /** Forgets the camera, for example while no world is shown; the next frame starts still and reseeds history. */
    public void reset() {
        tracking = false;
        yawSpeed = 0;
        pitchSpeed = 0;
    }

    /**
     * Tracks the camera for one frame and returns the pass to draw. Yaw and pitch are the camera's, in degrees;
     * view identifies the world and camera entity, whose change restarts the tracking like a long pause or a jump in
     * rotation does.
     */
    public Pass frame(float yaw, float pitch, Object view, long nanoTime) {
        frameSeconds = tracking ? (nanoTime - lastNanos) / 1e9f : 0;
        float turnYaw = wrapDegrees(yaw - lastYaw);
        float turnPitch = pitch - lastPitch;
        restarted = !tracking || view != this.view || frameSeconds <= 0 || frameSeconds > MAX_FRAME_SECONDS
                || Math.abs(turnYaw) > MAX_TURN_DEGREES || Math.abs(turnPitch) > MAX_TURN_DEGREES;
        if (restarted) {
            yawSpeed = 0;
            pitchSpeed = 0;
        } else {
            float blend = 1 - (float) Math.exp(-frameSeconds / SMOOTHING_SECONDS);
            yawSpeed += (turnYaw / frameSeconds - yawSpeed) * blend;
            pitchSpeed += (turnPitch / frameSeconds - pitchSpeed) * blend;
        }
        tracking = true;
        this.view = view;
        lastNanos = nanoTime;
        lastYaw = yaw;
        lastPitch = pitch;
        if (mode.is("Classic")) {
            return Pass.ACCUMULATE;
        }
        return Math.max(Math.abs(yawSpeed), Math.abs(pitchSpeed)) * shutterSeconds() < MIN_STREAK_DEGREES
                ? Pass.NONE : Pass.STREAKS;
    }

    /** Whether the last {@link #frame} restarted the tracking, after which a history must be seeded afresh. */
    public boolean restarted() {
        return restarted;
    }

    /**
     * Fills {@code out} with this frame's uniforms in the layout {@link MotionBlurShaders} documents: Reproject
     * (column-major), Lens and Pixel, 24 floats.
     *
     * @param tanHalfFov tangent of half the vertical field of view the world was drawn with
     * @param historyValid whether the version's history holds the previous frame at this size
     */
    public void uniforms(float[] out, float tanHalfFov, int width, int height, boolean historyValid) {
        float shutter = shutterSeconds();
        reprojection(out, lastYaw, lastPitch, lastYaw - yawSpeed * shutter, lastPitch - pitchSpeed * shutter);
        out[16] = tanHalfFov * width / Math.max(1, height);
        out[17] = tanHalfFov;
        out[18] = maxLength.floatValue() / 100;
        out[19] = quality.is("Low") ? 8 : quality.is("High") ? 20 : 12;
        out[20] = 1f / width;
        out[21] = 1f / height;
        // How much of the history survives this frame: a frame-rate independent fade set by Strength.
        out[22] = historyValid ? (float) Math.exp(-frameSeconds / (strength.floatValue() * 0.1f)) : 0;
        out[23] = historyValid ? 0 : 1;
    }

    private float shutterSeconds() {
        return strength.floatValue() * SHUTTER_SECONDS;
    }

    /**
     * Writes the rotation from the current view to the previous one as a column-major 4x4 matrix: the inverse of
     * the current camera rotation, then the previous camera rotation. Minecraft rotates the view by pitch about X,
     * then by yaw + 180 degrees about Y.
     */
    static void reprojection(float[] out, float yaw, float pitch, float previousYaw, float previousPitch) {
        double[] current = viewRotation(yaw, pitch);
        double[] previous = viewRotation(previousYaw, previousPitch);
        for (int column = 0; column < 4; column++) {
            for (int row = 0; row < 4; row++) {
                double value = 0;
                if (column < 3 && row < 3) {
                    // previous * transpose(current): transpose(current)[k][column] = current[column][k]
                    for (int k = 0; k < 3; k++) {
                        value += previous[row * 3 + k] * current[column * 3 + k];
                    }
                } else {
                    value = row == column ? 1 : 0;
                }
                out[column * 4 + row] = (float) value;
            }
        }
    }

    /** Row-major 3x3 rotation about X by pitch, then about Y by yaw + 180 degrees. */
    private static double[] viewRotation(float yaw, float pitch) {
        double a = Math.toRadians(pitch);
        double b = Math.toRadians(yaw) + Math.PI;
        double ca = Math.cos(a);
        double sa = Math.sin(a);
        double cb = Math.cos(b);
        double sb = Math.sin(b);
        // Rx(a) * Ry(b)
        return new double[]{
                cb, 0, sb,
                sa * sb, ca, -sa * cb,
                -ca * sb, sa, ca * cb
        };
    }

    private static float wrapDegrees(float degrees) {
        float wrapped = degrees % 360;
        if (wrapped >= 180) {
            wrapped -= 360;
        }
        if (wrapped < -180) {
            wrapped += 360;
        }
        return wrapped;
    }

    /** The pass a version draws for a frame. */
    public enum Pass {
        /** The camera is too still for a visible streak. */
        NONE,
        /** Smooth: blur every pixel along its camera-turn streak. */
        STREAKS,
        /** Classic: blend the frame into the history, then show the history. */
        ACCUMULATE
    }
}
