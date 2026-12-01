package cc.recte.module.impl;

import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.world2.WorldColorShaders;
import cc.recte.setting.ColorSetting;
import cc.recte.setting.NumberSetting;

/**
 * Two ways to recolor the world. The ambient tint multiplies the game's own lighting, so lit and shaded areas
 * shift together; versions apply it where they build the lightmap. The color grade runs over the finished world
 * and hand, before the GUI, as a full-screen pass ({@link WorldColorShaders}).
 */
public final class WorldColor extends Module {
    public static final String NO_SHADERS = "Shaders unavailable: only the ambient tint applies";
    public static final String GRADE_FAILED = "Color grade shader failed: see the game log";
    private static final int WHITE = 0xFFFFFFFF;

    // Ordered as the reference's inspector groups them: world ambience, color grading, then fine grading.
    private final NumberSetting ambientStrength = add(new NumberSetting("Ambient Strength",
            "Lighting tint strength; zero keeps native lighting", 0, 0, 1, 0.05));
    private final ColorSetting ambientColor = add(new ColorSetting("Ambient Color",
            "Flat tint of native world lighting", 0xFFAE79FF));
    private final NumberSetting saturation = add(new NumberSetting("Saturation", "Color intensity", 1, 0, 2, 0.05));
    private final NumberSetting exposure = add(new NumberSetting("Exposure", "Exposure stops", 0, -2, 2, 0.05));
    private final ColorSetting tint = add(new ColorSetting("Tint", "Overall multiplicative tint", WHITE));
    private final NumberSetting contrast = add(new NumberSetting("Contrast", "Mid-tone contrast", 1, 0.5, 1.5, 0.025));
    private final NumberSetting gamma = add(new NumberSetting("Gamma", "Display gamma adjustment", 1, 0.5, 2, 0.05));
    private final ColorSetting shadowTint = add(new ColorSetting("Shadow Tint", "Dark-region tint", WHITE));
    private final ColorSetting highlightTint = add(new ColorSetting("Highlight Tint", "Bright-region tint", WHITE));
    private final NumberSetting vignette = add(new NumberSetting("Vignette", "Subtle edge darkening", 0, 0, 0.4, 0.01));

    private String gradeProblem = "";

    public WorldColor() {
        super("WorldColor", "Changes the colors of the world", Category.COSMETICS);
        ambientColor.visibleWhen(() -> ambientStrength.get() > 0);
    }

    /**
     * Fills {@code out} with the grade parameters in the layout {@link WorldColorShaders} documents: Controls,
     * Tint, Shadows and Highlights, 16 floats.
     */
    public void gradeUniforms(float[] out) {
        out[0] = saturation.floatValue();
        out[1] = contrast.floatValue();
        out[2] = exposure.floatValue();
        out[3] = gamma.floatValue();
        rgb(tint.argb(), out, 4);
        out[7] = vignette.floatValue();
        rgb(shadowTint.argb(), out, 8);
        out[11] = 0;
        rgb(highlightTint.argb(), out, 12);
        out[15] = 0;
    }

    /**
     * Writes the factor each lighting channel is multiplied by to {@code out} as red, green, blue: white moved toward
     * Ambient Color by Ambient Strength. Returns false when that is white, so lighting stays native.
     */
    public boolean lightTint(float[] out) {
        float strength = ambientStrength.floatValue();
        int color = ambientColor.argb();
        if (strength <= 0 || (color & 0xFFFFFF) == 0xFFFFFF) {
            out[0] = 1;
            out[1] = 1;
            out[2] = 1;
            return false;
        }
        rgb(color, out, 0);
        for (int i = 0; i < 3; i++) {
            out[i] = 1 + (out[i] - 1) * strength;
        }
        return true;
    }

    /** Why the version cannot draw the grade, for {@link #status}; empty once it can. */
    public void setGradeProblem(String problem) {
        gradeProblem = problem;
    }

    @Override
    public String status() {
        return isEnabled() ? gradeProblem : "";
    }

    private static void rgb(int argb, float[] out, int offset) {
        out[offset] = (argb >> 16 & 0xFF) / 255f;
        out[offset + 1] = (argb >> 8 & 0xFF) / 255f;
        out[offset + 2] = (argb & 0xFF) / 255f;
    }
}
