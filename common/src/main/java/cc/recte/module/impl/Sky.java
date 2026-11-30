package cc.recte.module.impl;

import cc.recte.Recte;
import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.sky.SkyColors;
import cc.recte.module.impl.sky.SkyLayout;
import cc.recte.module.impl.sky.SkyStyle;
import cc.recte.module.impl.sky.SkySupport;
import cc.recte.platform.Services;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ColorSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;
import cc.recte.setting.Setting;
import cc.recte.theme.Theme;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.EnumSet;
import java.util.Set;

/**
 * Replaces the overworld and End sky with an animated one, in two families the reference client shows as this one
 * module. World styles (its CustomSky) draw a procedural sky on a cube around the camera, can keep vanilla's sun,
 * moon and clouds, and recolor atmospheric fog to their horizon. Shader styles (its Sky Shader) draw one of fifteen
 * full-screen animations and hide vanilla's sun, moon, stars and clouds once they draw. The version hooks decide
 * where a sky applies; this class turns the settings into each program's uniforms.
 */
public final class Sky extends Module {
    private static final Logger LOGGER = LogManager.getLogger(Recte.NAME);
    private static final int NEBULA_ZENITH = 0xFF080413;
    private static final int NEBULA_HORIZON = 0xFF171025;
    private static final double TAU = Math.PI * 2;

    private final ModeSetting style = add(new ModeSetting("Style",
            "Choose a sky. Classic and shader skies retain their own appearance settings",
            SkyStyle.WORLD_NEBULA.option(), options()));

    private final NumberSetting nebulaBrightness = add(new NumberSetting("Nebula Brightness",
            "Overall nebula exposure", 1, 0.2, 2, 0.05));
    private final NumberSetting nebulaSaturation = add(new NumberSetting("Nebula Saturation",
            "Nebula color richness", 0.9, 0, 1.5, 0.05));
    private final NumberSetting nebulaIntensity = add(new NumberSetting("Nebula Intensity",
            "Cloud and highlight strength", 0.85, 0, 1.5, 0.05));
    private final ColorSetting nebulaColor = add(new ColorSetting("Nebula Color", "Cloud artwork tint", 0xFFFFFFFF));
    private final NumberSetting causticIntensity = add(new NumberSetting("Caustic Intensity",
            "Brightness of converging light", 0.65, 0, 1.5, 0.05));
    private final ColorSetting oceanBaseColor = add(new ColorSetting("Ocean Base Color", "Deep water color",
            0xFF022B4F));
    private final ColorSetting oceanHighlightColor = add(new ColorSetting("Ocean Highlight Color",
            "Caustic light color", 0xFF46DCDD));
    private final NumberSetting exposure = add(new NumberSetting("Exposure", "Sky brightness", 1, 0.25, 2, 0.05));
    private final NumberSetting animationSpeed = add(new NumberSetting("Animation Speed",
            "Effect motion speed; zero freezes it", 0.5, 0, 2, 0.1));
    private final ModeSetting nebulaMotion = add(new ModeSetting("Nebula Motion",
            "Flowing clouds or the original slow drift", "Flow", "Flow", "Classic"));
    private final NumberSetting nebulaAnimationSpeed = add(new NumberSetting("Nebula Animation Speed",
            "Cloud motion multiplier; zero freezes cloud motion", 1, 0, 3, 0.1));
    private final NumberSetting nebulaRotationSpeed = add(new NumberSetting("Nebula Rotation Speed",
            "Degrees per second; zero stops rotation", 0.02, 0, 0.15, 0.01));
    private final NumberSetting rotationSpeed = add(new NumberSetting("Rotation Speed", "Degrees per second",
            0.02, -0.2, 0.2, 0.01));
    private final BooleanSetting stars = add(new BooleanSetting("Stars",
            "Keep a star field visible in the custom sky", true));
    private final NumberSetting starBrightness = add(new NumberSetting("Star Brightness", "Star field brightness",
            0.65, 0, 1, 0.05));
    private final NumberSetting starDensity = add(new NumberSetting("Star Density", "Procedural star field density",
            0.45, 0, 1, 0.05));
    private final BooleanSetting clouds = add(new BooleanSetting("Clouds", "Show vanilla clouds", false));
    private final BooleanSetting showVanillaSun = add(new BooleanSetting("Show Vanilla Sun", "Show Minecraft's sun",
            false));
    private final BooleanSetting showVanillaMoon = add(new BooleanSetting("Show Vanilla Moon",
            "Show Minecraft's moon", false));
    private final BooleanSetting horizonBlend = add(new BooleanSetting("Horizon Blend",
            "Subtle fade into the fog palette", true));
    private final BooleanSetting matchFog = add(new BooleanSetting("Match Fog",
            "Blend atmospheric fog into the horizon", true));
    private final NumberSetting fogDistance = add(new NumberSetting("Fog Distance",
            "Multiplier of vanilla atmospheric distance", 1, 0.1, 10, 0.1));
    private final NumberSetting nebulaFlowStrength = add(new NumberSetting("Nebula Flow Strength",
            "Cloud deformation", 0.35, 0, 1, 0.05));
    private final NumberSetting nebulaScale = add(new NumberSetting("Nebula Scale", "Cloud pattern scale",
            1, 0.5, 2, 0.05));
    private final NumberSetting causticScale = add(new NumberSetting("Caustic Scale", "Size of the fluid light cells",
            5, 2, 10, 0.25));
    private final NumberSetting causticDistortion = add(new NumberSetting("Caustic Distortion",
            "Fluid warping strength", 0.8, 0, 2, 0.1));
    private final ModeSetting skyQuality = add(new ModeSetting("Sky Quality", "Procedural noise and caustic detail",
            "High", "Low", "Medium", "High", "Ultra"));

    private final BooleanSetting themeColor = add(new BooleanSetting("Theme Color", "Use the client accent", true));
    private final ColorSetting customColor = add(new ColorSetting("Custom Color", "Sky tint", 0xFFFFFFFF));
    private final NumberSetting intensity = add(new NumberSetting("Intensity", "Pattern intensity",
            0.01, 0.001, 0.05, 0.001));
    private final NumberSetting alpha = add(new NumberSetting("Alpha", "Sky opacity", 1, 0.3, 1, 0.05));
    private final NumberSetting speed = add(new NumberSetting("Speed", "Animation speed", 1.2, 0.1, 5, 0.1));
    private final NumberSetting scale = add(new NumberSetting("Scale", "Pattern scale", 5, 1, 20, 0.5));
    private final NumberSetting lightningRate = add(new NumberSetting("Lightning Rate",
            "How often lightning strikes", 1, 0.25, 3, 0.05));

    /** Each style's integrated animation time in seconds, and the world styles' rotation in radians. */
    private final double[] times = new double[SkyStyle.values().length];
    private final double[] rotations = new double[SkyStyle.values().length];
    private final Set<SkyStyle> failed = EnumSet.noneOf(SkyStyle.class);
    /** Seconds of unpaused play since the first frame, the reference's tick clock. */
    private double seconds;
    private long lastFrameNanos;
    private SkyStyle lastDrawn;
    private double lastDrawnSeconds;

    public Sky() {
        super("Sky", "Choose a sky effect and adjust its appearance", Category.COSMETICS);
        addSearchAliases("CustomSky", "Sky Shader");
        for (SkyStyle each : SkyStyle.values()) {
            style.labelOption(each.option(), each.label());
        }
        Setting.Condition nebula = () -> style() == SkyStyle.WORLD_NEBULA;
        Setting.Condition ocean = () -> style() == SkyStyle.WORLD_OCEAN;
        Setting.Condition world = () -> style().isWorld();
        Setting.Condition shader = () -> !style().isWorld();
        Setting.Condition worldNotNebula = () -> style().isWorld() && style() != SkyStyle.WORLD_NEBULA;
        for (Setting<?> setting : new Setting<?>[]{nebulaBrightness, nebulaSaturation, nebulaIntensity, nebulaColor,
                nebulaMotion, nebulaAnimationSpeed, nebulaRotationSpeed, nebulaScale, stars}) {
            setting.visibleWhen(nebula);
        }
        nebulaFlowStrength.visibleWhen(() -> nebula.holds() && nebulaMotion.is("Flow"));
        for (Setting<?> setting : new Setting<?>[]{causticIntensity, oceanBaseColor, oceanHighlightColor,
                animationSpeed, causticScale, causticDistortion, skyQuality}) {
            setting.visibleWhen(ocean);
        }
        for (Setting<?> setting : new Setting<?>[]{exposure, rotationSpeed, horizonBlend}) {
            setting.visibleWhen(worldNotNebula);
        }
        starBrightness.visibleWhen(() -> stars.isVisible() && stars.isOn());
        starDensity.visibleWhen(starBrightness::isVisible);
        for (Setting<?> setting : new Setting<?>[]{clouds, showVanillaSun, showVanillaMoon, matchFog, fogDistance}) {
            setting.visibleWhen(world);
        }
        themeColor.visibleWhen(shader);
        customColor.visibleWhen(() -> shader.holds() && !themeColor.isOn());
        intensity.visibleWhen(() -> shader.holds() && !style().isCore());
        alpha.visibleWhen(() -> shader.holds() && !style().isCore());
        speed.visibleWhen(shader);
        scale.visibleWhen(() -> shader.holds() && !style().isCore() && style() != SkyStyle.BLACK_HOLE);
        lightningRate.visibleWhen(() -> style() == SkyStyle.THUNDERSTORM || style() == SkyStyle.VOLCANO);
    }

    private static String[] options() {
        SkyStyle[] styles = SkyStyle.values();
        String[] options = new String[styles.length];
        for (int i = 0; i < styles.length; i++) {
            options[i] = styles[i].option();
        }
        return options;
    }

    @Override
    protected void onEnable() {
        failed.clear();
        lastDrawn = null;
        for (SkyStyle each : SkyStyle.values()) {
            // The reference keeps the classic skies' motion when toggled and restarts the shader skies.
            if (!each.isWorld()) {
                times[each.ordinal()] = 0;
            }
        }
    }

    @Override
    public String status() {
        String reason = Services.get(SkySupport.class).unavailableReason();
        if (reason != null) {
            return reason;
        }
        SkyStyle current = style();
        return failed.contains(current) ? current.label() + " failed to load; showing the vanilla sky" : "";
    }

    public SkyStyle style() {
        return SkyStyle.byOption(style.get());
    }

    /** False once the selected style failed to load, until the module is turned off and on again. */
    public boolean canDraw() {
        return !failed.contains(style());
    }

    /** Stops drawing a style that could not load, as the reference does, and logs why once. */
    public void markFailed(SkyStyle failedStyle, String reason) {
        if (failed.add(failedStyle)) {
            LOGGER.error("Sky style {} failed; using the vanilla sky until the module is turned off and on: {}",
                    failedStyle.label(), reason);
        }
    }

    /** Once per rendered frame: the sky clock runs on unpaused time, so skies freeze while the game is paused. */
    public void beginFrame(long nanoTime, boolean paused) {
        if (lastFrameNanos != 0 && !paused) {
            seconds += (nanoTime - lastFrameNanos) / 1e9;
        }
        lastFrameNanos = nanoTime;
    }

    /**
     * Advances the selected style's animation to this frame and writes its {@code SkyPalette} uniforms into
     * {@code out} (at least {@link SkyLayout#MAX_FLOATS} long). The view is used by the shader styles only: the
     * render target in pixels, the camera yaw and pitch in radians (Minecraft's: yaw 0 faces +Z, pitch is positive
     * looking down) and the vertical field of view in degrees.
     */
    public void palette(float[] out, float width, float height, float yaw, float pitch, float fov) {
        SkyStyle current = style();
        // The first frame of a style, and the first after a pause in drawing, does not move it.
        double step = current == lastDrawn ? clamp(seconds - lastDrawnSeconds, 0, 0.1) : 0;
        lastDrawn = current;
        lastDrawnSeconds = seconds;
        int i = current.ordinal();
        switch (current) {
            case WORLD_NEBULA:
                advance(i, step, nebulaAnimationSpeed.get(), nebulaRotationSpeed.get());
                rgb(out, 0, nebulaPalette(NEBULA_ZENITH));
                rgb(out, 1, nebulaPalette(NEBULA_HORIZON));
                vec4(out, 2, (float) (seconds * animationSpeed.get()), 0, visibleStarBrightness(), 0);
                vec4(out, 3, nebulaBrightness.floatValue(), nebulaSaturation.floatValue(),
                        nebulaIntensity.floatValue(), starDensity.floatValue());
                vec4(out, 4, (float) times[i], (float) rotations[i], 0, 0);
                vec4(out, 5, nebulaMotion.is("Flow") ? 1 : 0, nebulaFlowStrength.floatValue(),
                        nebulaScale.floatValue(), 0);
                rgb(out, 6, nebulaColor.argb());
                break;
            case WORLD_OCEAN:
                advance(i, step, animationSpeed.get(), rotationSpeed.get());
                rgb(out, 0, oceanBaseColor.argb());
                rgb(out, 1, oceanBaseColor.argb());
                vec4(out, 2, (float) times[i], (float) rotations[i], exposure.floatValue(), horizonBlend.isOn() ? 1 : 0);
                vec4(out, 3, visibleStarBrightness(), starDensity.floatValue(), 0,
                        skyQuality.options().indexOf(skyQuality.get()));
                rgb(out, 4, oceanBaseColor.argb());
                rgb(out, 5, oceanHighlightColor.argb());
                vec4(out, 6, causticScale.floatValue(), causticIntensity.floatValue(), causticDistortion.floatValue(), 0);
                break;
            case WORLD_ISRAEL_FLAG:
                advance(i, step, animationSpeed.get(), rotationSpeed.get());
                vec4(out, 0, (float) rotations[i], exposure.floatValue(), horizonBlend.isOn() ? 1 : 0, 0);
                break;
            default:
                times[i] += step * speed.get();
                int tint = shaderTint();
                vec4(out, 0, (float) times[i], width, height, 0);
                vec4(out, 1, (tint >> 16 & 0xFF) / 255f, (tint >> 8 & 0xFF) / 255f, (tint & 0xFF) / 255f,
                        current.isCore() ? 1 : alpha.floatValue());
                // Speed is already in the integrated time.
                vec4(out, 2, 1, scale.floatValue(), intensity.floatValue(), lightningRate.floatValue());
                vec4(out, 3, yaw, pitch, fov, 0);
                break;
        }
    }

    private void advance(int style, double step, double speed, double degreesPerSecond) {
        times[style] += step * speed;
        rotations[style] = (rotations[style] + step * Math.toRadians(degreesPerSecond)) % TAU;
    }

    /** The Nebula's own stars; vanilla's stay hidden under every world style. */
    private float visibleStarBrightness() {
        return stars.isOn() && style() != SkyStyle.WORLD_ISRAEL_FLAG ? starBrightness.floatValue() : 0;
    }

    private int nebulaPalette(int base) {
        return SkyColors.adjust(base, nebulaSaturation.floatValue(), nebulaBrightness.floatValue());
    }

    private int shaderTint() {
        return themeColor.isOn() ? Theme.accent() : customColor.argb();
    }

    /** Whether atmospheric fog should take {@link #fogColor}: Match Fog for world styles, always for shader ones. */
    public boolean tintsFog() {
        return !style().isWorld() || matchFog.isOn();
    }

    /** The selected sky's horizon, opaque ARGB, for fog to blend into. */
    public int fogColor() {
        SkyStyle current = style();
        switch (current) {
            case WORLD_NEBULA:
                return nebulaPalette(NEBULA_HORIZON);
            case WORLD_OCEAN:
                return 0xFF000000 | oceanBaseColor.argb();
            case WORLD_ISRAEL_FLAG:
                return 0xFFFFFFFF;
            default:
                return SkyColors.shaderHorizon(current, shaderTint(), intensity.floatValue());
        }
    }

    /** World styles: how far atmospheric fog reaches, as a multiple of vanilla's. */
    public float fogDistance() {
        return fogDistance.floatValue();
    }

    /** World styles: whether vanilla clouds still draw. */
    public boolean showsClouds() {
        return clouds.isOn();
    }

    /** World styles: whether vanilla's sun draws over the sky. */
    public boolean showsVanillaSun() {
        return showVanillaSun.isOn();
    }

    /** World styles: whether vanilla's moon draws over the sky. */
    public boolean showsVanillaMoon() {
        return showVanillaMoon.isOn();
    }

    private static void rgb(float[] out, int field, int argb) {
        vec4(out, field, (argb >> 16 & 0xFF) / 255f, (argb >> 8 & 0xFF) / 255f, (argb & 0xFF) / 255f, 1);
    }

    private static void vec4(float[] out, int field, float x, float y, float z, float w) {
        out[field * 4] = x;
        out[field * 4 + 1] = y;
        out[field * 4 + 2] = z;
        out[field * 4 + 3] = w;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
