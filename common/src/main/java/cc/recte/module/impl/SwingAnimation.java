package cc.recte.module.impl;

import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.player.Transform;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;
import cc.recte.setting.Setting;

import java.util.Arrays;
import java.util.List;

/**
 * Replaces the main hand's first-person swing with a preset, optionally spins held items, and can slow the local
 * swing. Presets are written for the 1.9+ item frame: the arm position vanilla puts the item at, then rotations
 * around it. They hold the item in their own pose between swings, and drop vanilla's lowering on item switches.
 */
public final class SwingAnimation extends Module {
    private static final List<String> LEGACY_PRESETS = Arrays.asList("Mode 2", "Mode 3", "Mode 4");
    private static final List<String> STRENGTH_PRESETS = Arrays.asList("Module 1", "Module 2", "Module 3",
            "Module 4", "Module 6", "Module 7", "Shift", "Break", "Lunge", "Spear", "Jelly", "Shake");
    private static final List<String> PRESETS_WITHOUT_DOWN = Arrays.asList("Mode 1", "Mode 2", "Mode 3", "Mode 4",
            "Mode 5", "Module 8");
    private static final List<String> DISTANCE_PRESETS = Arrays.asList("Module 2", "Module 4", "Slant",
            "Triangle", "Shift", "Break", "Lunge", "Spear", "Down", "Jelly", "Shake");

    private static SwingAnimation instance;

    private final ModeSetting swing = add(new ModeSetting("Swing", "Swing preset", "Module 6",
            "Mode 1", "Mode 2", "Mode 3", "Mode 4", "Mode 5", "Module 1", "Module 2", "Module 3", "Module 4",
            "Module 5", "Module 6", "Module 7", "Module 8", "360", "Slant", "Triangle", "Shift", "Break", "Lunge",
            "Spear", "Down", "Jelly", "Shake"));
    private final NumberSetting legacyStrength = add(new NumberSetting("Legacy Strength",
            "Classic preset strength", 20, 20, 75, 0.1));
    private final NumberSetting swingStrength = add(new NumberSetting("Swing Strength",
            "Preset movement strength", 8, 1, 10, 0.1));
    private final NumberSetting angle = add(new NumberSetting("Angle", "Module 2 and Module 4 angle",
            100, 0, 360, 1));
    private final NumberSetting turn = add(new NumberSetting("Turn", "Shift and Break turn", 0, -90, 90, 0.5));
    private final NumberSetting downStrength = add(new NumberSetting("Down Strength",
            "Additional downward swing movement", 0, 0, 1, 0.05));
    private final NumberSetting distance = add(new NumberSetting("Distance", "Preset depth", 0.25, 0, 0.8, 0.01));
    private final BooleanSetting smoothMotion = add(new BooleanSetting("Smooth Motion", "Ease swing progress", true));
    private final NumberSetting smoothAmount = add(new NumberSetting("Smooth Amount", "Blend cubic easing",
            0.65, 0, 1, 0.05));
    private final NumberSetting motionCurve = add(new NumberSetting("Motion Curve", "Progress curve exponent",
            1, 0.45, 2.5, 0.05));
    private final BooleanSetting spinItems = add(new BooleanSetting("Item 360", "Continuously rotate held items",
            false));
    private final ModeSetting spinAxis = add(new ModeSetting("Spin Axis", "Continuous spin axis", "X",
            "X", "Y", "Z"));
    private final NumberSetting spinSpeed = add(new NumberSetting("Spin Speed", "Continuous spin speed",
            3.6, 0.2, 12, 0.1));
    private final BooleanSetting slow = add(new BooleanSetting("Slow", "Override local hand swing duration", false));
    private final NumberSetting speed = add(new NumberSetting("Speed", "Swing duration in ticks", 12, 1, 50, 1));

    private final TriangleCycle triangle = new TriangleCycle();
    // Spin angle in turns, integrated so changing the speed never jumps the item.
    private double spinTurns;
    private float spinTicks = Float.NaN;

    // Hidden in the reference too, kept only so its older configs load; nothing reads them.
    private final NumberSetting oldDuration = add(new NumberSetting("Duration", "", 1, 0.1, 5, 0.05));
    private final NumberSetting oldStrength = add(new NumberSetting("Strength", "", 1, 0.1, 5, 0.05));
    private final BooleanSetting onlyDuringSwing = add(new BooleanSetting("Only During Swing", "", false));
    private final BooleanSetting equipMotion = add(new BooleanSetting("Equip Motion", "", false));
    private final BooleanSetting animateOffhand = add(new BooleanSetting("Animate Offhand", "", false));

    public SwingAnimation() {
        super("SwingAnimation", "Change your swing animation and make held items spin", Category.COSMETICS);
        for (Setting<?> unused : new Setting<?>[] {oldDuration, oldStrength, onlyDuringSwing, equipMotion,
                animateOffhand}) {
            unused.visibleWhen(() -> false);
        }
        // The reference client's id for this module.
        addSearchAliases("Animations");
        swing.displayAs("Mode");
        legacyStrength.visibleWhen(() -> LEGACY_PRESETS.contains(swing.get()));
        swingStrength.visibleWhen(() -> STRENGTH_PRESETS.contains(swing.get()));
        angle.visibleWhen(() -> swing.is("Module 2") || swing.is("Module 4"));
        turn.visibleWhen(() -> swing.is("Shift") || swing.is("Break"));
        downStrength.visibleWhen(() -> !PRESETS_WITHOUT_DOWN.contains(swing.get()));
        distance.visibleWhen(() -> DISTANCE_PRESETS.contains(swing.get()));
        smoothAmount.visibleWhen(smoothMotion::isOn);
        spinAxis.visibleWhen(spinItems::isOn);
        spinSpeed.visibleWhen(spinItems::isOn);
        speed.visibleWhen(slow::isOn);
        swing.onChange(triangle::reset);
        instance = this;
    }

    /** The registered module while it is enabled, else null. */
    public static SwingAnimation enabled() {
        SwingAnimation module = instance;
        return module != null && module.isEnabled() ? module : null;
    }

    @Override
    protected void onEnable() {
        resetMotion();
    }

    @Override
    protected void onDisable() {
        resetMotion();
    }

    private void resetMotion() {
        triangle.reset();
        spinTurns = 0;
        spinTicks = Float.NaN;
    }

    /**
     * Appends the main hand's arm position and swing for raw swing progress 0..1, in place of vanilla's swing
     * translation, arm position and attack rotation.
     */
    public Transform swing(Transform out, boolean leftArm, float swingProgress) {
        float raw = clamp01(swingProgress);
        float progress = ease(raw);
        float rootSine = sin(Math.sqrt(progress) * Math.PI);
        float sine = sin(progress * Math.PI);
        float side = leftArm ? -1 : 1;
        float strength = swingStrength.floatValue();
        float swingAngle = strength * 10;
        float legacy = legacyStrength.floatValue();
        float depth = distance.floatValue();
        String preset = swing.get();

        if (preset.equals("Module 8")) {
            out.translate(side * -0.4f * rootSine, 0.2f * sin(Math.sqrt(progress) * 2 * Math.PI), -0.2f * sine);
        }
        out.translate(side * 0.56f, -0.52f, -0.72f);
        switch (preset) {
            case "Mode 1":
            case "Module 8":
                return attack(out, side, progress);
            case "Mode 2":
                return out.rotateX(50).rotateY(side * -60).rotateZ(side * (110 + legacy * rootSine));
            case "Mode 3":
                return out.rotateX(50)
                        .rotateY(side * (-30 * (1 - rootSine) - 30 + (legacy - 20) * rootSine))
                        .rotateZ(side * 110);
            case "Mode 4":
                return out.rotateY(side * 90).rotateZ(side * -30).rotateX(-80 - legacy * sine);
            case "Mode 5":
                return out.rotateX(-360 * progress);
            default:
                break;
        }

        float down = downStrength.floatValue();
        if (down > 0) {
            out.translate(0, -down * 0.18f * sine, 0);
        }
        switch (preset) {
            case "Module 1":
                return out.rotateY(side * (-45 - 20 * rootSine)).rotateZ(side * -20 * rootSine)
                        .rotateX(-80 * rootSine).rotateY(side * 45).rotateX(-swingAngle * sine);
            case "Module 2":
                return out.translate(0, 0.15f, -0.3f - depth).rotateY(side * 90).rotateZ(side * -60)
                        .rotateX(-angle.floatValue() - swingAngle * sine);
            case "Module 3":
                // progress * pi is added in degrees, as the reference client does: a nudge of at most pi degrees.
                return out.rotateX(progress * (float) Math.PI - swingAngle * sine);
            case "Module 4":
                return out.translate(0, 0.15f, -0.3f - depth).rotateY(side * 70).rotateZ(side * -30)
                        .scale(0.9f, 0.9f, 0.9f).rotateX(-angle.floatValue() - swingAngle * sine);
            case "Module 5":
                return out.rotateY(side * 45).rotateX(-20 * sine).rotateZ(side * -20 * sine).rotateX(-80 * sine)
                        .rotateY(side * -45);
            case "Module 6":
                return out.rotateY(side * (45 - 20 * sine)).rotateZ(side * -20 * sine).rotateX(-80 * sine)
                        .rotateY(side * -45).rotateX(-swingAngle * sine);
            case "Module 7":
                return out.translate(0, 0, -0.1f * strength * sine).rotateY(side * 75)
                        .rotateZ(side * (-37.5f * sine - 60)).rotateX(-75);
            case "360":
                return out.rotateX(-360 * progress);
            case "Slant":
                return out.translate(0, 0, -(0.3f + depth) * sine).rotateX(-35 * sine).rotateZ(side * 35 * sine);
            case "Triangle":
                return out.translate(0, 0.02f * sine, -depth * 0.35f * sine).rotateY(side * 45)
                        .rotateX(-triangle.angle(raw, progress)).rotateZ(side * 10 * sine).rotateY(side * -45);
            case "Shift":
            case "Break":
                return out.translate(side * 0.18f, 0.17f, -0.35f - depth).rotateY(side * 90)
                        .rotateZ(side * (preset.equals("Shift") ? -60 : -30))
                        .rotateX(-90 - swingAngle * sine + turn.floatValue());
            case "Lunge":
                return out.translate(side * (0.22f + 0.2f * sine), -0.04f + 0.1f * sine, -0.35f - depth - 0.28f * sine)
                        .rotateY(side * (45 - sine * swingAngle * 0.35f)).rotateZ(side * sine * -swingAngle * 0.3f)
                        .rotateX(-sine * swingAngle).rotateY(side * 30);
            case "Spear":
                return out.translate(0, 0.07f, -0.18f - depth - 0.22f * sine)
                        .scale(1, 1, 1 + sine * strength * 0.03f).rotateX(-90).rotateY(side * 20);
            case "Down":
                return out.translate(side * -0.18f * sine, 0.05f + 0.18f * sine, -0.22f - depth)
                        .rotateY(side * 65).rotateZ(side * 5).rotateX(-110 - 80 * sine);
            case "Jelly":
                return out.translate(0, 0.04f, -0.2f - depth - 0.2f * sine).rotateY(side * 35)
                        .scale(1, 1, 1 + sine * progress * strength * 0.06f).rotateX(-90);
            case "Shake":
                float shake = sin(progress * Math.PI * 8) * strength;
                return out.translate(0, 0.04f * sine, -0.2f - depth * 0.5f).rotateY(side * (110 + shake))
                        .rotateX(-110).rotateY(side * 75).rotateX(35 + shake);
            default:
                throw new IllegalStateException("Unknown swing preset " + preset);
        }
    }

    /** Vanilla's attack rotation, which Mode 1 and Module 8 keep. */
    private static Transform attack(Transform out, float side, float progress) {
        float rootSine = sin(Math.sqrt(progress) * Math.PI);
        return out.rotateY(side * (45 - 20 * sin(progress * progress * Math.PI)))
                .rotateZ(side * -20 * rootSine)
                .rotateX(-80 * rootSine)
                .rotateY(side * -45);
    }

    /** Progress shaped by Motion Curve, then blended toward a cubic ease-in-out by Smooth Amount. */
    private float ease(float raw) {
        float progress = raw;
        float curve = motionCurve.floatValue();
        if (Math.abs(curve - 1) > 0.001f) {
            progress = (float) Math.pow(progress, curve);
        }
        if (!smoothMotion.isOn()) {
            return progress;
        }
        float cubic = progress < 0.5f
                ? 4 * progress * progress * progress
                : 1 - (float) Math.pow(-2 * progress + 2, 3) / 2;
        return progress + (cubic - progress) * smoothAmount.floatValue();
    }

    public boolean spinsItems() {
        return spinItems.isOn();
    }

    /**
     * Appends the Item 360 turn. Ticks is the game time in ticks, including the partial tick; time only counts
     * forward, so the spin holds while the game is paused.
     */
    public Transform spin(Transform out, float ticks) {
        if (!Float.isNaN(spinTicks) && ticks > spinTicks) {
            // Spin Speed is a quarter turn per second per unit.
            spinTurns = (spinTurns + (ticks - spinTicks) / 20 * spinSpeed.get() / 4) % 1;
        }
        spinTicks = ticks;
        float degrees = (float) (spinTurns * 360);
        switch (spinAxis.get()) {
            case "Y":
                return out.rotateY(degrees);
            case "Z":
                return out.rotateZ(degrees);
            default:
                return out.rotateX(degrees);
        }
    }

    /** With Slow on, the local swing lasts Speed ticks. */
    public int swingDuration(int ticks) {
        return slow.isOn() ? speed.intValue() : ticks;
    }

    private static float sin(double radians) {
        return (float) Math.sin(radians);
    }

    private static float clamp01(float value) {
        return value > 0 ? Math.min(value, 1) : 0;
    }

    /**
     * Triangle turns the item a third of a circle per swing. Between swings it rests at the angle the next swing
     * starts from; the cycle advances as soon as a swing begins.
     */
    private static final class TriangleCycle {
        private static final float REST = 0.03f;
        private boolean armed = true;
        private int next;
        private int current;

        float angle(float raw, float progress) {
            if (raw < REST) {
                armed = true;
                return next * 120;
            }
            if (armed) {
                current = next;
                next = (next + 1) % 3;
                armed = false;
            }
            return current * 120 + progress * 120;
        }

        void reset() {
            armed = true;
            next = 0;
            current = 0;
        }
    }
}
