package cc.recte.module.impl;

import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.chams.ScreenShader;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ColorSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;
import cc.recte.setting.Setting;
import cc.recte.theme.Colors;
import cc.recte.theme.Theme;

/**
 * Colored afterimages (Echo Trail) or flames (Flame) trailing the first-person hands and items. Versions keep a
 * history texture of where the hand has been: each frame a history pass of {@link #shader} draws the new history
 * from the old one and the hand pass, then the same shader composites the history over the frame, additively for
 * Echo Trail and premultiplied for Flame.
 */
public final class EchoHand extends Module {
    /** A history older than this is stale: the hands were not drawn in between. */
    private static final long MAX_FRAME_GAP_NANOS = 250_000_000L;
    /** Squared distance in blocks: a move this far between frames is a teleport, which restarts the history. */
    private static final double TELEPORT_DISTANCE_SQ = 256;

    private static EchoHand instance;

    private final ModeSetting mode = add(new ModeSetting("Mode", "History material", "Echo Trail",
            "Echo Trail", "Flame"));
    private final BooleanSetting echoTrail = add(new BooleanSetting("Echo Trail", "Enable the echo trail material",
            true));
    private final NumberSetting strength = number("Strength", 0.75, 0.05, 1.5, 0.05);
    private final NumberSetting radius = number("Radius", 11, 2, 28, 0.5);
    private final NumberSetting trail = number("Trail", 0.84, 0.55, 0.96, 0.01);
    private final NumberSetting lag = number("Lag", 1.15, 0, 3, 0.05);
    private final ColorSetting color = add(new ColorSetting("Color", "Echo color and opacity", 0xC8E6DDD2));
    private final BooleanSetting outsideOnly = add(new BooleanSetting("Outside Only",
            "Keep echoes outside the current hand silhouette", true));
    private final ModeSetting flameColorMode = add(new ModeSetting("Flame Color", "Flame color source", "Custom",
            "Custom", "Client", "Rainbow"));
    private final ColorSetting flameColor = add(new ColorSetting("Flame Color Value", "Flame color and opacity",
            0xE6FFFFFF));
    private final NumberSetting flameStrength = number("Flame Strength", 0.85, 0, 2, 0.05);
    private final NumberSetting riseSpeed = number("Rise Speed", 0, 0, 2, 0.05);
    private final NumberSetting wobble = number("Wobble", 0.65, 0, 2, 0.05);
    private final NumberSetting length = number("Length", 0.95, 0.1, 2.5, 0.05);
    private final NumberSetting flameBrightness = number("Flame Brightness", 0.9, 0, 2, 0.05);
    private final NumberSetting width = number("Width", 1, 0.1, 3, 0.05);
    private final NumberSetting fire = number("Fire", 1, 0, 3, 0.05);
    private final NumberSetting turbulence = number("Turbulence", 1, 0, 3, 0.05);
    private final BooleanSetting onlyItems = add(new BooleanSetting("Only Items",
            "Require an item in either hand for the flame material", false));

    private final HandSway sway = new HandSway();
    private boolean historyStale = true;
    private Object world;
    private Object player;
    private double lastX;
    private double lastY;
    private double lastZ;
    private long startNanos;
    private long lastFrameNanos;
    private float frameSeconds = 1 / 60f;
    private float seconds;
    private String unavailable = "";

    public EchoHand() {
        super("EchoHand", "Leaves colored afterimages behind your hands and items in first person",
                Category.COSMETICS);
        echoTrail.visibleWhen(() -> !isFlame());
        Setting.Condition echoVisible = () -> !isFlame() && echoTrail.isOn();
        strength.visibleWhen(echoVisible);
        radius.visibleWhen(echoVisible);
        trail.visibleWhen(echoVisible);
        lag.visibleWhen(echoVisible);
        color.visibleWhen(echoVisible);
        outsideOnly.visibleWhen(echoVisible);
        for (NumberSetting setting : new NumberSetting[] {flameStrength, riseSpeed, wobble, length, flameBrightness,
                width, fire, turbulence}) {
            setting.visibleWhen(this::isFlame);
        }
        flameColorMode.visibleWhen(this::isFlame);
        flameColor.visibleWhen(() -> isFlame() && flameColorMode.is("Custom"));
        onlyItems.visibleWhen(this::isFlame);
        mode.onChange(() -> historyStale = true);
        echoTrail.onChange(() -> historyStale = true);
        instance = this;
    }

    private NumberSetting number(String name, double defaultValue, double min, double max, double step) {
        return add(new NumberSetting(name, name + " of the history material", defaultValue, min, max, step));
    }

    /** The registered module while it is enabled, else null. */
    public static EchoHand enabled() {
        EchoHand module = instance;
        return module != null && module.isEnabled() ? module : null;
    }

    @Override
    protected void onDisable() {
        historyStale = true;
    }

    @Override
    public String status() {
        return unavailable;
    }

    /** Called by a version that cannot draw the effect, with the reason the click GUI shows. */
    public void unavailable(String reason) {
        unavailable = reason;
    }

    public boolean isFlame() {
        return mode.is("Flame");
    }

    /** The history and composite shader of the current material. */
    public ScreenShader shader() {
        return isFlame() ? ScreenShader.ECHO_FLAME : ScreenShader.ECHO;
    }

    /** Whether the current material draws at all; {@code holdsItem} is whether either hand holds an item. */
    public boolean draws(boolean holdsItem) {
        return isFlame() ? !onlyItems.isOn() || holdsItem : echoTrail.isOn();
    }

    /**
     * Starts a frame of the hand pass with the camera's yaw and pitch in degrees. Returns true when the version
     * must clear its history first: the material changed, the world or player is new, the player teleported, or
     * the hands were not drawn for a while.
     */
    public boolean beginFrame(long nanoTime, Object world, Object player, double x, double y, double z, float yaw,
                              float pitch) {
        double dx = x - lastX;
        double dy = y - lastY;
        double dz = z - lastZ;
        boolean restart = historyStale || world != this.world || player != this.player
                || dx * dx + dy * dy + dz * dz > TELEPORT_DISTANCE_SQ
                || nanoTime - lastFrameNanos > MAX_FRAME_GAP_NANOS;
        if (restart) {
            historyStale = false;
            this.world = world;
            this.player = player;
            sway.reset();
            startNanos = nanoTime;
            frameSeconds = 1 / 60f;
        } else {
            frameSeconds = (float) Math.min((nanoTime - lastFrameNanos) / 1e9, 0.1);
        }
        lastFrameNanos = nanoTime;
        lastX = x;
        lastY = y;
        lastZ = z;
        seconds = (nanoTime - startNanos) / 1e9f;
        sway.update(yaw, pitch, isFlame() ? 1 : lag.floatValue());
        return restart;
    }

    /** Fills {@code EchoParameters} for the history pass or the composite of a frame of the given size. */
    public float[] parameters(float[] out, int frameWidth, int frameHeight, boolean composite) {
        out[0] = frameWidth;
        out[1] = frameHeight;
        out[2] = (isFlame() ? flameStrength : strength).floatValue();
        out[3] = radius.floatValue();
        out[4] = trail.floatValue();
        out[5] = lag.floatValue();
        out[6] = composite ? 1 : 0;
        out[7] = seconds;
        out[8] = sway.offsetX;
        out[9] = sway.offsetY;
        out[10] = outsideOnly.isOn() ? 1 : 0;
        out[11] = frameSeconds;
        ScreenShader.putColor(out, 12, materialColor());
        out[16] = riseSpeed.floatValue();
        out[17] = wobble.floatValue();
        out[18] = length.floatValue();
        out[19] = flameBrightness.floatValue();
        out[20] = width.floatValue();
        out[21] = fire.floatValue();
        out[22] = turbulence.floatValue();
        out[23] = 0;
        return out;
    }

    private int materialColor() {
        if (!isFlame()) {
            return color.argb();
        }
        switch (flameColorMode.get()) {
            case "Client":
                return 0xE6000000 | Theme.ACCENT & 0xFFFFFF;
            case "Rainbow":
                return 0xE6000000 | Colors.hsb(seconds / 4 % 1, 0.72f, 1) & 0xFFFFFF;
            default:
                return flameColor.argb();
        }
    }

    /**
     * A damped spring driven by camera turns, in screen fractions: the history is sampled this far off, so old
     * silhouettes lag behind the hand as the view turns.
     */
    static final class HandSway {
        float offsetX;
        float offsetY;
        private float lastYaw;
        private float lastPitch;
        private float velocityX;
        private float velocityY;
        private boolean initialized;

        void update(float yaw, float pitch, float lag) {
            if (!initialized) {
                lastYaw = yaw;
                lastPitch = pitch;
                initialized = true;
                return;
            }
            float turn = wrapDegrees(yaw - lastYaw);
            float tilt = pitch - lastPitch;
            lastYaw = yaw;
            lastPitch = pitch;
            float targetX = clamp(turn * 0.002f * lag, 0.065f);
            float targetY = clamp(-tilt * 0.002f * lag, 0.065f);
            velocityX = (velocityX + (targetX - offsetX) * 0.18f) * 0.74f;
            velocityY = (velocityY + (targetY - offsetY) * 0.18f) * 0.74f;
            offsetX = clamp((offsetX + velocityX) * 0.92f, 0.075f);
            offsetY = clamp((offsetY + velocityY) * 0.92f, 0.075f);
        }

        void reset() {
            initialized = false;
            offsetX = offsetY = lastYaw = lastPitch = velocityX = velocityY = 0;
        }

        private static float clamp(float value, float limit) {
            return Math.max(-limit, Math.min(limit, value));
        }

        static float wrapDegrees(float degrees) {
            float wrapped = degrees % 360;
            return wrapped >= 180 ? wrapped - 360 : wrapped < -180 ? wrapped + 360 : wrapped;
        }
    }
}
