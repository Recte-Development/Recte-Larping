package cc.recte.module.impl;

import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.terrain.TerrainMaterials;
import cc.recte.module.impl.terrain.TerrainWorld;
import cc.recte.module.impl.terrain.VolumetricWater;
import cc.recte.platform.Services;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.NumberSetting;

/**
 * A water material for translucent terrain: rolling waves, screen-space reflections and refraction, depth color,
 * shoreline foam and caustics, plus an underwater grade and, with Volumetric, droplet water where it is poured.
 */
public final class RealisticWater extends Module {
    private final NumberSetting intensity = add(new NumberSetting("Intensity", "Strength of the water material",
            100, 0, 100, 5).suffix("%"));
    private final NumberSetting waves = add(new NumberSetting("Waves", "Height of rolling surface waves",
            60, 0, 100, 5).suffix("%"));
    private final BooleanSetting worldReflections = add(new BooleanSetting("World reflections",
            "Reflect visible surroundings; costs GPU time", true));
    private final BooleanSetting foam = add(new BooleanSetting("Foam", "Shoreline foam and waterfall streaks", true));
    private final BooleanSetting caustics = add(new BooleanSetting("Caustics",
            "Sunlight patterns on the bed of shallow water", true));
    private final BooleanSetting underwater = add(new BooleanSetting("Underwater",
            "Clear depth color, light shafts and caustics beneath water", true));
    private final BooleanSetting volumetric = add(new BooleanSetting("Volumetric",
            "Poured or newly released water becomes persistent droplets; real fluid still controls swimming and drowning",
            false));
    private final VolumetricWater droplets = new VolumetricWater();

    public RealisticWater() {
        super("Realistic Water", "Rolling waves, reflections, refraction, depth color and shoreline foam",
                Category.COSMETICS);
        volumetric.onChange(() -> {
            droplets.reset();
            TerrainMaterials.refreshChunks();
        });
    }

    @Override
    protected void onEnable() {
        TerrainMaterials.refreshChunks();
    }

    @Override
    protected void onDisable() {
        droplets.reset();
        TerrainMaterials.refreshChunks();
    }

    @Override
    public void onTick() {
        if (!volumetricActive()) {
            // Already empty unless the material fell back, and a fallback rebuilds meshes without droplet tags.
            droplets.reset();
            return;
        }
        TerrainWorld world = Services.get(TerrainWorld.class);
        if (world.level() != null && world.player() != null && !world.paused()) {
            droplets.tick(world);
        }
    }

    @Override
    public String status() {
        return isEnabled() ? TerrainMaterials.status(TerrainMaterials.Material.WATER) : "";
    }

    /** Volumetric is on and the water material can be drawn. */
    public boolean volumetricActive() {
        return isEnabled() && volumetric.isOn() && TerrainMaterials.available(TerrainMaterials.Material.WATER);
    }

    public VolumetricWater droplets() {
        return droplets;
    }

    /** 0 to 1. */
    public float intensity() {
        return intensity.floatValue() / 100f;
    }

    public float waves() {
        return waves.floatValue() / 100f;
    }

    public boolean worldReflections() {
        return worldReflections.isOn();
    }

    public boolean foam() {
        return foam.isOn();
    }

    public boolean caustics() {
        return caustics.isOn();
    }

    public boolean underwater() {
        return underwater.isOn();
    }
}
