package cc.recte.module.impl;

import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.world.DistanceFogShaders;
import cc.recte.module.impl.world.WorldShaders;
import cc.recte.platform.Services;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ColorSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;

/**
 * Height-aware distance fog drawn over the world as a full-screen pass, blended on top of vanilla's own fog so it
 * can only add haze. Valleys and the sea stay hazy while high ground rises out of it; the sky only gets a low band
 * over the horizon.
 */
public final class Fog extends Module {
    /** Clear Sky keeps vanilla's sky fog at least this far away, in blocks. It touches the sky dome only. */
    public static final float CLEAR_SKY_END = 512f;
    /** The underground fade moves at most this much per second, the reference's 0.04 per tick. */
    private static final double FADE_PER_SECOND = 0.8;

    private final NumberSetting startDistance = add(new NumberSetting("Start Distance",
            "Clear range before fog begins, in blocks", 0, 0, 256, 4));
    private final NumberSetting endDistance = add(new NumberSetting("End Distance",
            "Distance where fog reaches full density, in blocks", 48, 16, 1024, 8));
    private final NumberSetting height = add(new NumberSetting("Height",
            "Fog thins above sea level over this many blocks", 256, 8, 256, 4));
    private final NumberSetting sunGlow = add(new NumberSetting("Sun Glow",
            "Warm light scattered through the fog toward the sun", 0.45, 0, 1, 0.05));
    private final ModeSetting color = add(new ModeSetting("Color",
            "Sky follows the native and sky module fog color", "Sky", "Sky", "Custom"));
    private final ColorSetting customColor = add(new ColorSetting("Custom Color",
            "Fog color when Color is Custom", 0xFFB9C7D9));
    private final NumberSetting skyHeight = add(new NumberSetting("Sky Height",
            "Degrees above the horizon the fog covers the sky; zero keeps the sky clear", 30, 0, 30, 1));
    private final BooleanSetting clearSky = add(new BooleanSetting("Clear Sky",
            "Keep vanilla fog from climbing high up the sky", true));
    private final BooleanSetting fadeUnderground = add(new BooleanSetting("Fade Underground",
            "Fade the fog where the camera cannot see the sky", true));
    private final ModeSetting dimensionFilter = add(new ModeSetting("Dimension Filter",
            "Choose where the fog appears", "Overworld", "Overworld", "All"));

    private double fade = 1;
    private long fadeNanos;

    public Fog() {
        super("Fog", "Adds soft fog in the distance without covering the sky", Category.COSMETICS);
        customColor.visibleWhen(() -> color.is("Custom"));
    }

    @Override
    protected void onEnable() {
        fade = 1;
        fadeNanos = 0;
    }

    @Override
    public String status() {
        if (!isEnabled()) {
            return "";
        }
        WorldShaders shaders = Services.get(WorldShaders.class);
        if (!shaders.supported()) {
            return "Off: this graphics driver cannot run shaders";
        }
        return shaders.shaderPackActive() ? "Paused while a shader pack is in use" : "";
    }

    /** Whether the fog shows in a dimension; overworldSky is true where the dimension draws the overworld sky. */
    public boolean appliesTo(boolean overworldSky) {
        return overworldSky || dimensionFilter.is("All");
    }

    public boolean clearsSky() {
        return clearSky.isOn();
    }

    /**
     * Moves the underground fade toward the camera's sky light and returns it, from 0 (no fog) to 1. Sky light is
     * 0..15, or -1 when the camera's chunk is not loaded, which holds the fade where it is.
     */
    public float updateFade(int skyLight, long nanoTime) {
        double target;
        if (!fadeUnderground.isOn()) {
            target = 1;
        } else if (skyLight < 0) {
            target = fade;
        } else {
            target = clamp((skyLight - 3) / 7.0, 0, 1);
        }
        double seconds = fadeNanos == 0 ? 0 : Math.min((nanoTime - fadeNanos) / 1e9, 0.1);
        fadeNanos = nanoTime;
        double step = FADE_PER_SECOND * seconds;
        fade += clamp(target - fade, -step, step);
        return (float) fade;
    }

    /**
     * Fills {@code out} with the pass parameters in the layout {@link DistanceFogShaders} documents: Camera, Range,
     * Tint and Sun, 16 floats. Camera height is above sea level; the native fog color is 0..1 RGB; the sun angle is
     * in radians, 0 at noon; rain is 0..1.
     *
     * @param translucentStep true for the pass after translucent terrain that fogs only the surfaces it added
     */
    public void passParameters(float[] out, float cameraHeight, float fogRed, float fogGreen, float fogBlue,
                               float sunAngle, float rain, float density, boolean translucentStep) {
        float start = startDistance.floatValue();
        out[0] = cameraHeight;
        out[1] = 1f / height.floatValue();
        out[2] = translucentStep ? 1 : 0;
        out[3] = 0;
        out[4] = start;
        out[5] = Math.max(endDistance.floatValue(), start + 8);
        out[6] = density;
        out[7] = (float) Math.sin(Math.toRadians(skyHeight.get()));
        if (color.is("Custom")) {
            int rgb = customColor.argb();
            out[8] = (rgb >> 16 & 0xFF) / 255f;
            out[9] = (rgb >> 8 & 0xFF) / 255f;
            out[10] = (rgb & 0xFF) / 255f;
        } else {
            out[8] = (float) clamp(fogRed, 0, 1);
            out[9] = (float) clamp(fogGreen, 0, 1);
            out[10] = (float) clamp(fogBlue, 0, 1);
        }
        out[11] = sunGlow.floatValue();
        float cos = (float) Math.cos(sunAngle);
        out[12] = (float) -Math.sin(sunAngle);
        out[13] = cos;
        out[14] = 0;
        // The glow fades out as the sun sets and under rain clouds.
        out[15] = smoothstep(-0.08f, 0.14f, cos) * (1 - (float) clamp(rain, 0, 1) * 0.85f);
    }

    private static float smoothstep(float edge0, float edge1, float x) {
        float t = (float) clamp((x - edge0) / (edge1 - edge0), 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
