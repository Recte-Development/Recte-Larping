package cc.recte.module.impl;

import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.terrain.TerrainMaterials;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.NumberSetting;

/**
 * Sways leaves, vines, plants and natural trees in a gusty wind, in the terrain vertex shader. Which blocks sway
 * is baked into chunk meshes, so changing it rebuilds them.
 */
public final class WavingFoliage extends Module {
    private final BooleanSetting leaves = add(new BooleanSetting("Leaves", "Leaves and vines sway", true));
    private final BooleanSetting trees = add(new BooleanSetting("Trees",
            "Bend natural trees from their planted base; log buildings stay still", true));
    private final BooleanSetting plants = add(new BooleanSetting("Plants",
            "Grass, flowers, crops and saplings bend from their base", true));
    private final NumberSetting strength = add(new NumberSetting("Strength", "How far foliage sways",
            1, 0.2, 3, 0.1));
    private final NumberSetting speed = add(new NumberSetting("Speed", "Wind animation speed", 1, 0.2, 3, 0.1));
    private final NumberSetting gusts = add(new NumberSetting("Gusts", "Variation in wind strength",
            60, 0, 100, 5).suffix("%"));

    public WavingFoliage() {
        super("Waving Foliage", "Trees, grass, flowers and crops sway in wind and passing gusts", Category.COSMETICS);
        trees.visibleWhen(leaves::isOn);
        leaves.onChange(TerrainMaterials::refreshChunks);
        trees.onChange(TerrainMaterials::refreshChunks);
        plants.onChange(TerrainMaterials::refreshChunks);
    }

    @Override
    protected void onEnable() {
        TerrainMaterials.refreshChunks();
    }

    @Override
    protected void onDisable() {
        TerrainMaterials.refreshChunks();
    }

    @Override
    public String status() {
        return isEnabled() ? TerrainMaterials.status(TerrainMaterials.Material.FOLIAGE) : "";
    }

    public boolean leaves() {
        return leaves.isOn();
    }

    public boolean trees() {
        return trees.isOn();
    }

    public boolean plants() {
        return plants.isOn();
    }

    public float strength() {
        return strength.floatValue();
    }

    public float speed() {
        return speed.floatValue();
    }

    /** 0 to 1. */
    public float gusts() {
        return gusts.floatValue() / 100f;
    }
}
