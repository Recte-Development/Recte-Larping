package cc.recte.module.impl;

import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.terrain.TerrainMaterials;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;

/**
 * Darkens sky-exposed ground and lays puddles, or a flooded sheet, over it that mirror the sky and the sun, with
 * rain rings. World reflections trace the visible scene in screen space after entities are drawn.
 */
public final class WetGround extends Module {
    private final ModeSetting style = add(new ModeSetting("Style",
            "Patches of puddles or a reflective sheet across exposed ground", "Puddles", "Puddles", "Flooded"));
    private final NumberSetting puddles = add(new NumberSetting("Puddles", "Coverage of exposed ground",
            45, 0, 100, 5).suffix("%"));
    private final NumberSetting wetness = add(new NumberSetting("Wetness",
            "Soaked look: darker soil, wider puddles and mirror-like reflections", 50, 0, 100, 5).suffix("%"));
    private final NumberSetting shine = add(new NumberSetting("Shine",
            "Strength of sky, world and sun reflections", 70, 0, 100, 5).suffix("%"));
    private final BooleanSetting worldReflections = add(new BooleanSetting("World reflections",
            "Reflect visible trees, buildings and entities; costs GPU time", true));
    private final BooleanSetting raindrops = add(new BooleanSetting("Raindrops",
            "Expanding rings disturb puddle reflections", true));
    private final BooleanSetting wetterInRain = add(new BooleanSetting("Wetter in rain",
            "Rain increases puddle coverage and sheen", true));

    public WetGround() {
        super("Wet Ground", "Damp soil, reflective puddles and rain rings on exposed terrain", Category.COSMETICS);
        puddles.visibleWhen(() -> style.is("Puddles"));
    }

    @Override
    public String status() {
        return isEnabled() ? TerrainMaterials.status(TerrainMaterials.Material.WET) : "";
    }

    public boolean flooded() {
        return style.is("Flooded");
    }

    /** Coverage, 0 to 1. */
    public float puddles() {
        return puddles.floatValue() / 100f;
    }

    public float wetness() {
        return wetness.floatValue() / 100f;
    }

    public float shine() {
        return shine.floatValue() / 100f;
    }

    public boolean worldReflections() {
        return worldReflections.isOn();
    }

    public boolean raindrops() {
        return raindrops.isOn();
    }

    public boolean wetterInRain() {
        return wetterInRain.isOn();
    }
}
