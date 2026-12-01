package cc.recte.module.impl;

import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.chams.ColorQuads;
import cc.recte.module.impl.chams.CrystalModels;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ColorSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;
import cc.recte.theme.Colors;
import cc.recte.theme.Theme;

/**
 * End crystal colors and motion, or a Gem, Orb or Prism model in place of the vanilla one. Versions scale the vanilla
 * crystal's size, spin and bob, recolor it while {@link #recolorsVanilla} holds, and for the custom models skip the
 * vanilla model of crystals {@link #replacesModel} within {@link #RANGE_SQ} of the player and draw
 * {@link #drawModel} in the world pass instead.
 */
public final class CrystalChams extends Module {
    /** Squared distance from the player in blocks within which crystals get the custom model. */
    public static final double RANGE_SQ = 96 * 96;
    /** At most this many crystals a frame get the custom model. */
    public static final int MAX_CRYSTALS = 128;
    private static final int ORIGINAL_MODEL_COLOR = 0xFFC76BFF;

    private static CrystalChams instance;

    private final ModeSetting model = add(new ModeSetting("Model", "Crystal appearance", "Vanilla",
            "Vanilla", "Gem", "Orb", "Prism"));
    private final ModeSetting colorMode = add(new ModeSetting("Color mode", "Crystal palette", "Theme",
            "Theme", "Custom", "Rainbow", "Original"));
    private final ColorSetting color = add(new ColorSetting("Color", "Custom crystal tint", 0xFFE9B949));
    private final NumberSetting opacity = add(new NumberSetting("Opacity", "Crystal opacity in percent",
            100, 10, 100, 5).suffix("%"));
    private final BooleanSetting glow = add(new BooleanSetting("Glow", "Full brightness and luminous core", true));
    private final BooleanSetting rings = add(new BooleanSetting("Rings", "Thin orbiting rings", true));
    private final NumberSetting size = add(new NumberSetting("Size", "Visual scale in percent", 100, 20, 300, 5)
            .suffix("%"));
    private final NumberSetting spinRate = add(new NumberSetting("Spin rate", "Rotation speed in percent",
            100, 0, 600, 10).suffix("%"));
    private final NumberSetting bounce = add(new NumberSetting("Bounce", "Bob height in percent", 100, 0, 300, 10)
            .suffix("%"));
    private final ModeSetting base = add(new ModeSetting("Base", "Base plate visibility", "Default",
            "Default", "Always", "Never"));

    public CrystalChams() {
        super("Crystal Chams", "Change end crystal colors and motion, or swap them for Gem, Orb or Prism models",
                Category.COSMETICS);
        color.visibleWhen(() -> colorMode.is("Custom"));
        rings.visibleWhen(() -> !model.is("Vanilla"));
        instance = this;
    }

    /** The registered module while it is enabled, else null. */
    public static CrystalChams enabled() {
        CrystalChams module = instance;
        return module != null && module.isEnabled() ? module : null;
    }

    /** Multiplies the vanilla crystal's size. */
    public float scale() {
        return size.floatValue() / 100;
    }

    /** Multiplies the vanilla crystal's spin. */
    public float spinScale() {
        return spinRate.floatValue() / 100;
    }

    /** Multiplies the vanilla crystal's bob height. */
    public float bounceScale() {
        return bounce.floatValue() / 100;
    }

    /** Whether to show the base plate, or null to keep the crystal's own choice. */
    public Boolean showsBase() {
        return base.is("Default") ? null : base.is("Always");
    }

    /** True while a custom model replaces the vanilla one. */
    public boolean replacesModel() {
        return !model.is("Vanilla");
    }

    /** Whether the vanilla model is drawn with {@link #tint} instead of as it is. */
    public boolean recolorsVanilla() {
        return !colorMode.is("Original") || translucent() || glow.isOn();
    }

    /** The vanilla model is drawn full bright, without shading. */
    public boolean glows() {
        return glow.isOn();
    }

    /** The vanilla model is blended rather than opaque. */
    public boolean translucent() {
        return opacity.get() < 100;
    }

    /** The color of a crystal at world position x, z, with the opacity as its alpha. */
    public int tint(double x, double z) {
        return tint((int) (x * 7 + z * 13), System.nanoTime() / 1e9);
    }

    private int tint(int seed, double seconds) {
        int argb;
        switch (colorMode.get()) {
            case "Custom":
                argb = color.argb();
                break;
            case "Original":
                argb = 0xFFFFFFFF;
                break;
            case "Rainbow":
                argb = Colors.hsb((float) ((seconds * 0.12 + seed * 0.13) % 1), 0.7f, 1);
                break;
            default:
                argb = Colors.lerp(Theme.ACCENT, Theme.ACCENT_SECONDARY, 0.5 + 0.5 * Math.sin(seconds + seed * 0.1));
                break;
        }
        return Colors.withAlpha(argb, opacity.get() / 100);
    }

    /**
     * Draws a crystal's custom model: its position in the world and the camera's, its age in ticks with the partial
     * tick, and whether vanilla would draw its base. The glow pass draws only the luminous cores, unshaded.
     */
    public void drawModel(ColorQuads out, double x, double y, double z, double cameraX, double cameraY,
                          double cameraZ, float age, boolean showsBottom, boolean glowPass) {
        if (glowPass && !glow.isOn()) {
            return;
        }
        double wave = Math.sin(age * 0.2) / 2 + 0.5;
        double bob = (wave * wave + wave) * 0.4 * bounceScale();
        int tint = colorMode.is("Original") ? Colors.withAlpha(ORIGINAL_MODEL_COLOR, opacity.get() / 100)
                : tint((int) (x * 7 + z * 13), System.nanoTime() / 1e9);
        Boolean showsBase = showsBase();
        CrystalModels.draw(out, model.get(), (float) (x - cameraX), (float) (y - cameraY), (float) (z - cameraZ),
                (float) bob, age, Math.toRadians(age * 3 * spinScale()), scale(), tint, rings.isOn(),
                showsBase == null ? showsBottom : showsBase, glowPass);
    }
}
