package cc.recte.module.impl;

import cc.recte.Recte;
import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.terrain.SnowSimulation;
import cc.recte.module.impl.terrain.SnowTrail;
import cc.recte.module.impl.terrain.TerrainMaterials;
import cc.recte.module.impl.terrain.TerrainWorld;
import cc.recte.platform.Services;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;

/**
 * Powder snow over sky-exposed ground and roofs, with wind-shaped drifts, sparkle and footprints that fill back
 * in, plus local snowfall that replaces the world's own precipitation while it shows. Snowfall works even where the
 * terrain material cannot be drawn.
 */
public final class SnowGround extends Module {
    private final NumberSetting coverage = add(new NumberSetting("Coverage",
            "Snow coverage on exposed ground and roofs", 100, 0, 100, 5).suffix("%"));
    private final NumberSetting depth = add(new NumberSetting("Depth",
            "Soft drift relief and snow along upper edges", 75, 0, 100, 5).suffix("%"));
    private final NumberSetting sparkle = add(new NumberSetting("Sparkle", "Small sunlit ice crystals",
            30, 0, 100, 5).suffix("%"));
    private final BooleanSetting snowfall = add(new BooleanSetting("Snowfall",
            "Falling snow even in clear server weather", true));
    private final NumberSetting density = add(new NumberSetting("Density", "Falling snow density",
            85, 0, 100, 5).suffix("%"));
    private final NumberSetting wind = add(new NumberSetting("Wind", "Sideways drift and rolling gusts",
            35, 0, 100, 5).suffix("%"));
    private final NumberSetting radius = add(new NumberSetting("Radius", "Snowfall radius around the camera",
            24, 12, 40, 2).suffix(" blocks"));
    private final ModeSetting quality = add(new ModeSetting("Quality", "Snow detail and bounded flake count",
            "High", "Low", "Medium", "High"));
    private final BooleanSetting footsteps = add(new BooleanSetting("Footsteps",
            "Clear powder beneath you and leave a soft walking trail", true));
    private final NumberSetting trailTime = add(new NumberSetting("Trail Time",
            "Seconds before walking trails fill back in", 12, 2, 30, 1).suffix("s"));

    private final SnowSimulation simulation = new SnowSimulation();
    private final SnowTrail trail = new SnowTrail();
    private Object level;
    private Object player;
    private double feetX, feetY, feetZ;

    public SnowGround() {
        super("Snow Ground", "Deep powder, wind-shaped snow drifts and dense falling snow", Category.COSMETICS);
        density.visibleWhen(snowfall::isOn);
        wind.visibleWhen(snowfall::isOn);
        radius.visibleWhen(snowfall::isOn);
        trailTime.visibleWhen(footsteps::isOn);
        footsteps.onChange(trail::clear);
        snowfall.onChange(simulation::reset);
        radius.onChange(simulation::reset);
        quality.onChange(() -> {
            simulation.reset();
            TerrainMaterials.refreshChunks();
        });
    }

    /** The flake budget of a quality level. */
    public static int flakeLimit(int qualityLevel) {
        return qualityLevel >= 2 ? 3200 : qualityLevel == 1 ? 1600 : 800;
    }

    @Override
    protected void onEnable() {
        reset();
        TerrainMaterials.refreshChunks();
    }

    @Override
    protected void onDisable() {
        reset();
        TerrainMaterials.refreshChunks();
    }

    @Override
    public void onTick() {
        TerrainWorld world = Services.get(TerrainWorld.class);
        if (world.level() == null || world.player() == null) {
            reset();
            return;
        }
        if (level != world.level() || player != world.player()) {
            reset();
            level = world.level();
            player = world.player();
        }
        if (world.paused()) {
            return;
        }
        feetX = world.feetX();
        feetY = world.feetY();
        feetZ = world.feetZ();
        if (footsteps.isOn()) {
            trail.record(feetX, feetY, feetZ, world.walking(), TerrainMaterials.seconds(), trailTime.get());
        } else {
            trail.clear();
        }
        if (snowfallActive()) {
            simulation.tick(world.cameraX(), world.cameraY(), world.cameraZ(), radius.get(), density.get() / 100,
                    wind.get() / 100, flakeLimit(qualityLevel()), world::roof);
        } else {
            simulation.reset();
        }
    }

    /**
     * Before drawing a frame: the player's interpolated feet for the footstep under them, and the flakes to draw
     * around the camera.
     */
    public void prepareFrame(double feetX, double feetY, double feetZ, double cameraX, double cameraY,
                             double cameraZ, float partialTicks) {
        if (level == null) {
            return;
        }
        this.feetX = feetX;
        this.feetY = feetY;
        this.feetZ = feetZ;
        if (snowfallActive()) {
            simulation.prepareFrame(cameraX, cameraY, cameraZ, partialTicks);
        } else {
            simulation.reset();
        }
    }

    /** Writes the footsteps for the material block; see {@link SnowTrail#write}. */
    public void writeTrail(float[] out, int offset, double cameraX, double cameraY, double cameraZ, double seconds) {
        trail.write(out, offset, cameraX, cameraY, cameraZ, feetX, feetY, feetZ, seconds, trailTime.get(),
                footsteps.isOn() && level != null && TerrainMaterials.available(TerrainMaterials.Material.SNOW));
    }

    @Override
    public String status() {
        return isEnabled() ? TerrainMaterials.status(TerrainMaterials.Material.SNOW) : "";
    }

    /** Snowfall is on, has any density, and no module hides weather. */
    public boolean snowfallActive() {
        return isEnabled() && snowfall.isOn() && density.get() > 0 && !weatherHidden();
    }

    /** Flakes are on screen, so the world's own rain and snow stay hidden. */
    public boolean snowfallVisible() {
        return snowfallActive() && simulation.visibleCount() > 0;
    }

    public SnowSimulation simulation() {
        return simulation;
    }

    /** 0 to 1. */
    public float coverage() {
        return coverage.floatValue() / 100f;
    }

    public float depth() {
        return depth.floatValue() / 100f;
    }

    public float sparkle() {
        return sparkle.floatValue() / 100f;
    }

    /** 0 for Low, 1 for Medium, 2 for High. */
    public int qualityLevel() {
        return quality.is("High") ? 2 : quality.is("Medium") ? 1 : 0;
    }

    private void reset() {
        simulation.reset();
        trail.clear();
        level = null;
        player = null;
    }

    /** NoWeather is a separate module; it is found by name so Snow Ground runs with or without it. */
    private static boolean weatherHidden() {
        Module noWeather = Recte.modules().byName("NoWeather");
        return noWeather != null && noWeather.isEnabled();
    }
}
