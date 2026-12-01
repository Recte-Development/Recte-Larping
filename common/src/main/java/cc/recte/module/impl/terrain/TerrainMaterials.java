package cc.recte.module.impl.terrain;

import cc.recte.Recte;
import cc.recte.module.Module;
import cc.recte.module.impl.RealisticWater;
import cc.recte.module.impl.SnowGround;
import cc.recte.module.impl.WavingFoliage;
import cc.recte.module.impl.WetGround;
import cc.recte.module.impl.world.EnabledModules;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * What the four terrain material modules share with each version's terrain renderer: which materials the renderer
 * can apply, whether it failed, and which vertex tags chunk meshes carry. Foliage, water and snow are tagged into
 * the alpha byte of chunk vertex colors when a mesh is built (see {@link VertexTags}), so turning them on or off
 * bumps {@link #meshGeneration()} and the version rebuilds its chunk meshes.
 */
public final class TerrainMaterials {
    /** What each module draws, so a renderer can say which of them it applies. */
    public enum Material {
        FOLIAGE, WATER, WET, SNOW
    }

    private static final Logger LOGGER = LogManager.getLogger(Recte.NAME);
    private static final String FALLBACK = "Material fallback";
    private static final long START = System.nanoTime();

    // Read by chunk builder threads.
    private static volatile boolean leafTags;
    private static volatile boolean treeTags;
    private static volatile boolean plantTags;
    private static volatile boolean waterTags;
    private static volatile boolean snowTags;
    /** Cells along each edge of a snowy top face where the renderer subdivides it for drift relief. */
    private static volatile int snowCells = 3;
    private static volatile int meshGeneration;
    private static volatile boolean failed;
    private static volatile int supported = (1 << Material.values().length) - 1;
    private static volatile String offReason = "";
    private static boolean meshesTagged;

    private TerrainMaterials() {
    }

    /** Seconds since the client started: the clock of shader animation and footstep ages. */
    public static double seconds() {
        return (System.nanoTime() - START) / 1e9;
    }

    /** Changes whenever chunk meshes must be rebuilt because the tags they would carry changed. */
    public static int meshGeneration() {
        return meshGeneration;
    }

    /**
     * Re-reads which tags meshes carry and asks for a rebuild when any tagging module is on, or was on for the
     * current meshes. Call after a tagging module or one of its tag settings changes.
     */
    public static synchronized void refreshChunks() {
        WavingFoliage foliage = EnabledModules.get(WavingFoliage.class);
        boolean foliageOn = foliage != null && available(Material.FOLIAGE);
        leafTags = foliageOn && foliage.leaves();
        treeTags = leafTags && foliage.trees();
        plantTags = foliageOn && foliage.plants();
        waterTags = EnabledModules.get(RealisticWater.class) != null && available(Material.WATER);
        SnowGround snow = EnabledModules.get(SnowGround.class);
        snowTags = snow != null && available(Material.SNOW);
        snowCells = snow != null && snow.qualityLevel() >= 2 ? 3 : 2;
        boolean tagged = foliage != null || EnabledModules.get(RealisticWater.class) != null || snow != null;
        if (tagged || meshesTagged) {
            meshesTagged = tagged;
            meshGeneration++;
        }
    }

    public static boolean tagsLeaves() {
        return leafTags;
    }

    /** Natural trees bend from their planted base; implies {@link #tagsLeaves()}. */
    public static boolean tagsTrees() {
        return treeTags;
    }

    public static boolean tagsPlants() {
        return plantTags;
    }

    public static boolean tagsWater() {
        return waterTags;
    }

    public static boolean tagsSnow() {
        return snowTags;
    }

    public static boolean tagsFoliage() {
        return leafTags || plantTags;
    }

    public static int snowCells() {
        return snowCells;
    }

    /** True when the renderer can apply the material right now. */
    public static boolean available(Material material) {
        return !failed && offReason.isEmpty() && (supported & 1 << material.ordinal()) != 0;
    }

    /** True when the material's module is on and the renderer can apply it. */
    public static boolean active(Material material) {
        return available(material) && EnabledModules.get(moduleOf(material)) != null;
    }

    /** True when any material module is on, whether or not it can be applied. */
    public static boolean anyModuleOn() {
        for (Material material : Material.values()) {
            if (EnabledModules.get(moduleOf(material)) != null) {
                return true;
            }
        }
        return false;
    }

    /** The materials this version's renderer applies; the others show the fallback status. */
    public static void setSupported(Material... materials) {
        int bits = 0;
        for (Material material : materials) {
            bits |= 1 << material.ordinal();
        }
        if (bits != supported) {
            supported = bits;
            refreshChunks();
        }
    }

    /** Turns every material off with a reason the modules show, such as a shader pack taking over; "" clears it. */
    public static void setOff(String reason) {
        if (!reason.equals(offReason)) {
            offReason = reason;
            refreshChunks();
        }
    }

    /**
     * A render stage threw: every material falls back to vanilla terrain until {@link #retry()}, which versions
     * call after a resource reload.
     */
    public static void fail(String stage, RuntimeException error) {
        if (!failed) {
            failed = true;
            LOGGER.error("Terrain materials failed at stage {}; vanilla terrain until the next resource reload", stage,
                    error);
            refreshChunks();
        }
    }

    public static void retry() {
        if (failed) {
            failed = false;
            refreshChunks();
        }
    }

    public static boolean hasFailed() {
        return failed;
    }

    /** The line an enabled module shows under its name: why its material is not drawn, or "". */
    public static String status(Material material) {
        if (!offReason.isEmpty()) {
            return offReason;
        }
        return available(material) ? "" : FALLBACK;
    }

    private static Class<? extends Module> moduleOf(Material material) {
        switch (material) {
            case FOLIAGE:
                return WavingFoliage.class;
            case WATER:
                return RealisticWater.class;
            case WET:
                return WetGround.class;
            default:
                return SnowGround.class;
        }
    }
}
