package cc.recte.module.impl;

import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.chams.FlameEmitter;
import cc.recte.module.impl.chams.SpriteQuads;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ColorSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;

import java.util.Random;

/**
 * Flame particles rising from the first-person hands. Versions call {@link #drawHand} where each hand is drawn, with
 * that hand's transform, and draw the quads additively (src alpha, one), depth tested without depth writes, with the
 * sprite of {@link #glowSprite} from {@code FlameSprites}.
 */
public final class FlameHands extends Module {
    /** Squared distance in blocks between ticks that counts as a teleport and drops the flames. */
    private static final double TELEPORT_DISTANCE_SQ = 64;
    /**
     * The fist of a first-person arm in the player model's frame, in blocks: the shoulder pivot is 5 px out and 2 px
     * down, and the fist 10 px on along the arm. Arm hooks get the model's frame, whose origin is off screen below
     * the arm, so an arm's flames start at its fist as an item's start where it is held.
     */
    public static final float FIST_X = 5 / 16f;
    public static final float FIST_Y = 12 / 16f;

    private static FlameHands instance;

    private final ModeSetting hands = add(new ModeSetting("Hands", "Hands that emit flames", "Both",
            "Both", "Main Only", "Off Only"));
    private final ModeSetting renderMode = add(new ModeSetting("Render Mode", "Particle texture", "Bloom",
            "Bloom", "Glow"));
    private final ModeSetting colorMode = add(new ModeSetting("Color Mode", "Particle color animation", "Static",
            "Static", "Gradient", "Rainbow"));
    private final ColorSetting primaryColor = add(new ColorSetting("Primary Color", "Color at emission", 0xFFFF5014));
    private final ColorSetting secondaryColor = add(new ColorSetting("Secondary Color", "Gradient destination",
            0xFFFFC800));
    private final NumberSetting size = add(new NumberSetting("Size", "Particle diameter", 0.25, 0.05, 0.8, 0.01));
    private final NumberSetting density = add(new NumberSetting("Density", "Particles emitted per second per hand",
            100, 10, 300, 5));
    private final NumberSetting lifetime = add(new NumberSetting("Lifetime", "Particle life in seconds",
            0.35, 0.1, 2, 0.05));
    private final NumberSetting buoyancy = add(new NumberSetting("Buoyancy", "Upward acceleration", 0.5, 0, 2, 0.05));
    private final NumberSetting turbulence = add(new NumberSetting("Turbulence", "Random swirling motion",
            0.3, 0, 1, 0.05));
    private final NumberSetting inertiaLag = add(new NumberSetting("Inertia Lag",
            "Response to camera and player movement", 0.5, 0, 1, 0.05));
    private final BooleanSetting onlyWhenHolding = add(new BooleanSetting("Only When Holding",
            "Emit only from hands holding an item", false));

    /** Indexed by screen side: right arm, then left arm. */
    private final FlameEmitter[] emitters = {new FlameEmitter(new Random()), new FlameEmitter(new Random())};
    private Object world;
    private Object player;
    private double lastX;
    private double lastY;
    private double lastZ;

    public FlameHands() {
        super("Flame Hands", "Puts animated flames on your hands in first person", Category.COSMETICS);
        inertiaLag.displayAs("Inertia/Lag");
        primaryColor.visibleWhen(() -> !colorMode.is("Rainbow"));
        secondaryColor.visibleWhen(() -> colorMode.is("Gradient"));
        hands.onChange(this::clear);
        onlyWhenHolding.onChange(this::clear);
        instance = this;
    }

    /** The registered module while it is enabled, else null. */
    public static FlameHands enabled() {
        FlameHands module = instance;
        return module != null && module.isEnabled() ? module : null;
    }

    @Override
    protected void onEnable() {
        clear();
    }

    @Override
    protected void onDisable() {
        clear();
        world = null;
        player = null;
    }

    private void clear() {
        for (FlameEmitter emitter : emitters) {
            emitter.clear();
        }
    }

    /**
     * Drops the flames when the world or player changed or the player moved more than 8 blocks since the last call.
     * Versions call it once a frame before the hands are drawn; a hand that is not drawn for a moment loses its
     * flames on its own.
     */
    public void sync(Object world, Object player, double x, double y, double z) {
        double dx = x - lastX;
        double dy = y - lastY;
        double dz = z - lastZ;
        if (world != this.world || player != this.player || dx * dx + dy * dy + dz * dz > TELEPORT_DISTANCE_SQ) {
            clear();
        }
        this.world = world;
        this.player = player;
        lastX = x;
        lastY = y;
        lastZ = z;
    }

    /** True for the Glow render mode's sprite, false for Bloom's. */
    public boolean glowSprite() {
        return renderMode.is("Glow");
    }

    /**
     * Steps one hand's flames to {@code seconds} and writes them as view-space quads. {@code modelView} is the hand's
     * transform into view space (column-major) where the hand is drawn; yaw and pitch are the camera's in degrees and
     * the velocity is the player's in camera space, in blocks per tick. A hand the settings exclude loses its flames.
     */
    public void drawHand(boolean leftArm, boolean mainArm, boolean holding, float[] modelView, double seconds,
                         float yaw, float pitch, float velocityX, float velocityY, float velocityZ, SpriteQuads out) {
        FlameEmitter emitter = emitters[leftArm ? 1 : 0];
        if (!emits(mainArm, holding)) {
            emitter.clear();
            return;
        }
        FlameEmitter.Style style = new FlameEmitter.Style(size.floatValue(), density.floatValue(),
                lifetime.floatValue(), buoyancy.floatValue(), turbulence.floatValue(), inertiaLag.floatValue(),
                primaryColor.argb(), secondaryColor.argb(), colorMode.get());
        emitter.update(seconds, yaw, pitch, velocityX, velocityY, velocityZ, holding, style);
        emitter.draw(modelView, style, out);
    }

    private boolean emits(boolean mainArm, boolean holding) {
        return (!onlyWhenHolding.isOn() || holding) && (!hands.is("Main Only") || mainArm)
                && (!hands.is("Off Only") || !mainArm);
    }
}
