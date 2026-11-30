package cc.recte.theme;

import cc.recte.config.Config;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ColorSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;
import cc.recte.setting.Setting;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The click GUI's look-and-feel options from the reference's GUI Settings page, kept in the GUI state of config.json
 * under {@value #STATE} with the reference's keys, outside profiles as the reference keeps them in its menu file.
 * A saved value of the wrong type, out of range or not a whole number where one is needed keeps the default.
 */
public final class InterfacePreferences {
    public static final String STATE = "interface";
    public static final int[] SWATCHES = {0xFF18181B, 0xFFEF4444, 0xFFF97316, 0xFFEAB308, 0xFF22C55E, 0xFF06B6D4,
            0xFF3B82F6, 0xFFA855F7, 0xFFEC4899};

    public final ColorSetting primary = new ColorSetting("Primary", "Primary theme color", 0xFFEAEAEA);
    public final ColorSetting secondary = new ColorSetting("Secondary", "Secondary theme color", 0xFFA0A0A0);
    public final BooleanSetting gradient = new BooleanSetting("Animation gradient",
            "Animate the GUI accent between primary and secondary", false);
    public final ModeSetting open = new ModeSetting("Open", "How the GUI appears", "Fade",
            "Fade", "Slide", "Pop", "Zoom", "CRT");
    public final NumberSetting speed = new NumberSetting("Speed", "Opening and closing duration in milliseconds",
            280, 100, 1000, 10);
    public final NumberSetting opacity = new NumberSetting("Opacity", "Window and navigation opacity",
            0.67, 0, 1, 0.01).displayAsPercent();
    public final ModeSetting backdrop = new ModeSetting("Style",
            "What the GUI draws behind its window while in a world. Dim darkens the world without light", "None",
            "Gradient", "Dim", "None");
    public final NumberSetting dim = new NumberSetting("Dim",
            "How much the backdrop darkens the world, in percent. Not used with None", 0.42, 0, 0.9, 0.01)
            .displayAsPercent();
    public final NumberSetting blur = new NumberSetting("Blur",
            "Blur behind the glass while in a world: 0 is none, 2 the usual strength, 4 the heaviest", 2, 0, 4, 1);
    public final ModeSetting blurArea = new ModeSetting("Blur area",
            "Blur only behind the window, or the whole world while the GUI is open", "Window", "Window", "Everywhere");
    public final ModeSetting cards = new ModeSetting("Cards",
            "Module cards: Filled, an Outline only, or Flat without a contour", "Filled", "Filled", "Outline", "Flat");
    public final ModeSetting enabledCards = new ModeSetting("Enabled cards",
            "How an enabled module stands out: a Glow with an accent wash, only the Tint, an accent Text title, or None",
            "Glow", "Glow", "Tint", "Text", "None");
    public final ModeSetting switches = new ModeSetting("Switches", "Pill, Square or Minimal switches", "Pill",
            "Pill", "Square", "Minimal");
    public final ModeSetting sliders = new ModeSetting("Sliders", "Pill, Minimal or Classic sliders", "Pill",
            "Pill", "Minimal", "Classic");
    public final NumberSetting rounding = new NumberSetting("Rounding",
            "Corner rounding of the window, cards and controls, in percent. 0 gives square corners", 1, 0, 2, 0.05)
            .displayAsPercent();
    public final BooleanSetting accentGlow = new BooleanSetting("Accent glow",
            "A soft accent glow breathing around the window", true);
    public final BooleanSetting ripple = new BooleanSetting("Ripple",
            "A ripple spreads from the pointer when you click a module card", true);
    public final BooleanSetting hoverLift = new BooleanSetting("Hover lift",
            "Module cards rise a little under the pointer", true);
    public final NumberSetting scale = new NumberSetting("Scale",
            "ClickUI size in percent. Larger sizes are limited by the window size.", 1, 0.5, 2, 0.05)
            .displayAsPercent();
    public final BooleanSetting sounds = new BooleanSetting("GUI sounds",
            "Clicks, switches, page changes and typing play short sounds", true);

    private final Config config;
    /** Each preference by its key in the GUI state. */
    private final Map<String, Setting<?>> byKey = new LinkedHashMap<String, Setting<?>>();

    public InterfacePreferences(Config config) {
        this.config = config;
        byKey.put("accent", primary);
        byKey.put("secondary", secondary);
        byKey.put("clickGuiGradient", gradient);
        byKey.put("clickGuiAnimation", open);
        byKey.put("clickGuiDuration", speed);
        byKey.put("clickGuiOpacity", opacity);
        byKey.put("clickGuiBackdrop", backdrop);
        byKey.put("clickGuiDim", dim);
        byKey.put("clickGuiBlur", blur);
        byKey.put("clickGuiBlurArea", blurArea);
        byKey.put("clickGuiCardStyle", cards);
        byKey.put("clickGuiEnabledStyle", enabledCards);
        byKey.put("clickGuiSwitchStyle", switches);
        byKey.put("clickGuiSliderStyle", sliders);
        byKey.put("clickGuiRounding", rounding);
        byKey.put("clickGuiAccentGlow", accentGlow);
        byKey.put("clickGuiRipple", ripple);
        byKey.put("clickGuiHoverLift", hoverLift);
        byKey.put("clickGuiScale", scale);
        byKey.put("clickGuiSounds", sounds);
        JsonElement saved = config.gui().get(STATE);
        if (saved != null && saved.isJsonObject()) {
            for (Map.Entry<String, Setting<?>> entry : byKey.entrySet()) {
                load(entry.getValue(), saved.getAsJsonObject().get(entry.getKey()));
            }
        }
        for (Setting<?> setting : byKey.values()) {
            setting.onChange(this::save);
        }
    }

    private static void load(Setting<?> setting, JsonElement value) {
        if (setting instanceof NumberSetting) {
            NumberSetting number = (NumberSetting) setting;
            if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) {
                return;
            }
            double saved = value.getAsDouble();
            boolean whole = number.step() == Math.rint(number.step());
            if (saved < number.min() || saved > number.max() || whole && saved != Math.rint(saved)) {
                return;
            }
        } else if (setting instanceof ModeSetting) {
            boolean offered = value != null && value.isJsonPrimitive()
                    && ((ModeSetting) setting).options().contains(value.getAsString());
            if (!offered) {
                return;
            }
        }
        Config.decode(setting, value);
    }

    private void save() {
        JsonObject saved = new JsonObject();
        for (Map.Entry<String, Setting<?>> entry : byKey.entrySet()) {
            saved.add(entry.getKey(), Config.encode(entry.getValue()));
        }
        config.gui().add(STATE, saved);
        config.markDirty();
    }

    /** Puts both accents back to the reference's grey ones. */
    public void resetPalette() {
        primary.reset();
        secondary.reset();
    }
}
