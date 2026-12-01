package cc.recte.module.impl;

import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.chams.ScreenShader;
import cc.recte.setting.ColorSetting;
import cc.recte.setting.NumberSetting;

/**
 * An animated two-color gradient outline, fill and glow on the first-person hands and held items. Versions copy the
 * frame before the hand pass, find the hand from what the pass changed, and run the {@code hand_mask}, {@code edge},
 * {@code blur} and {@code composite} shaders with {@link #parameters}.
 */
public final class HandChams extends Module {
    private static HandChams instance;

    private final ColorSetting color1 = add(new ColorSetting("Color 1", "First gradient color", 0xFF0096FF));
    private final ColorSetting color2 = add(new ColorSetting("Color 2", "Second gradient color", 0xFF0A2878));
    private final NumberSetting lineWidth = add(new NumberSetting("Line Width", "Outline radius in screen pixels",
            2, 1, 8, 0.5));
    private final NumberSetting outlineOpacity = add(new NumberSetting("Outline Opacity",
            "Silhouette border opacity", 1, 0, 1, 0.05));
    private final NumberSetting fillOpacity = add(new NumberSetting("Fill Opacity", "Gradient inside the silhouette",
            0.25, 0, 1, 0.05));
    private final NumberSetting glowRadius = add(new NumberSetting("Glow Radius", "Gaussian halo radius in pixels",
            12, 0, 32, 1));
    private final NumberSetting glowIntensity = add(new NumberSetting("Glow Intensity", "Soft halo strength",
            0.75, 0, 1, 0.05));
    private final NumberSetting speed = add(new NumberSetting("Speed", "Gradient cycles per second", 0.5, 0, 3, 0.1));
    private final NumberSetting gradientScale = add(new NumberSetting("Gradient Scale",
            "Gradient repetitions across the screen", 1, 0.25, 4, 0.25));

    private double phase;
    private long phaseNanos = Long.MIN_VALUE;
    private String unavailable = "";

    public HandChams() {
        super("Hand Chams", "Puts animated gradient outlines, fill and glow on your hands and held items",
                Category.COSMETICS);
        glowRadius.visibleWhen(() -> glowIntensity.get() > 0);
        instance = this;
    }

    /** The registered module while it is enabled, else null. */
    public static HandChams enabled() {
        HandChams module = instance;
        return module != null && module.isEnabled() ? module : null;
    }

    @Override
    protected void onDisable() {
        phase = 0;
        phaseNanos = Long.MIN_VALUE;
    }

    @Override
    public String status() {
        return unavailable;
    }

    /** Called by a version that cannot draw the effect, with the reason the click GUI shows. */
    public void unavailable(String reason) {
        unavailable = reason;
    }

    /** Whether the halo passes run, which takes both a radius and an intensity. */
    public boolean glows() {
        return glowRadius.get() > 0 && glowIntensity.get() > 0;
    }

    /** Moves the gradient on by the time since the last frame; call once per frame before {@link #parameters}. */
    public void advance(long nanoTime) {
        if (phaseNanos != Long.MIN_VALUE && nanoTime >= phaseNanos) {
            phase = (phase + (nanoTime - phaseNanos) / 1e9 * Math.max(0, speed.get())) % 1;
        }
        phaseNanos = nanoTime;
    }

    /**
     * Fills {@code ChamsParameters} for one pass on a frame of the given size. The blur passes take their
     * direction in pixels per tap; the others pass 0, 0.
     */
    public float[] parameters(float[] out, int width, int height, float blurX, float blurY) {
        out[0] = lineWidth.floatValue();
        out[1] = gradientScale.floatValue();
        out[2] = fillOpacity.floatValue();
        out[3] = outlineOpacity.floatValue();
        out[4] = 0;
        out[5] = (float) phase;
        out[6] = glowRadius.floatValue();
        out[7] = glows() ? glowIntensity.floatValue() : 0;
        ScreenShader.putColor(out, 8, color1.argb());
        ScreenShader.putColor(out, 12, color2.argb());
        out[16] = blurX;
        out[17] = blurY;
        out[18] = 0;
        out[19] = 0;
        out[20] = 1f / width;
        out[21] = 1f / height;
        out[22] = 0;
        out[23] = 0;
        return out;
    }
}
