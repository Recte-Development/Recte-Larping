package cc.recte.module.impl.terrain;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Material codes the terrain shaders read from the alpha byte of chunk vertex colors. Vanilla writes chunk vertices
 * opaque (alpha 255), so any other value is a tag; the shaders set the alpha back to 1 before shading.
 */
public final class VertexTags {
    /** Leaves of a natural tree: 2 plus their height above the tree's base in quarter blocks, up to 99. */
    static final int TREE_LEAVES = 2;
    /** Logs of a natural tree: 100 plus their height above the base in half blocks, up to 149. */
    static final int TREE_LOG = 100;
    /** Plants: 150 plus how far up the plant the vertex sits, in fiftieths of a block, up to 240. */
    static final int PLANT = 150;
    /** Water the Volumetric option turned into droplets; the water shader hides it. */
    public static final int VOLUMETRIC_WATER = 150;
    public static final int FALLING_WATER = 160;
    /** Flowing water: 192 plus the flow direction in 32 steps counter-clockwise from +X. */
    public static final int FLOWING_WATER = 192;
    public static final int STILL_WATER = 224;
    /** A snowy top corner pressed against a neighbor's collision box, so drift relief keeps it in place. */
    public static final int SNOW_PINNED = 249;
    public static final int SNOW_SIDE = 251;
    public static final int SNOW_TOP = 252;
    public static final int VINE = 253;
    public static final int LEAVES = 254;
    /** How far tree scans walk up or down, in blocks. */
    static final int TREE_REACH = 24;

    public enum Kind {
        NONE, LEAVES, VINE, PLANT, LOG
    }

    /** 1.21.11 plants that no sapling, flower or crop tag covers. */
    private static final Set<String> MODERN_PLANTS = new HashSet<String>(Arrays.asList(
            "short_grass", "tall_grass", "short_dry_grass", "tall_dry_grass", "fern", "large_fern", "dead_bush",
            "sweet_berry_bush", "azalea", "flowering_azalea", "pink_petals", "leaf_litter", "wildflowers", "bush",
            "firefly_bush", "cactus_flower", "torchflower_crop", "pitcher_crop", "pitcher_plant"));
    /**
     * The same plants under 1.8.9 and 1.12.2 names: grass and ferns, tall flowers, flowers, saplings and crops.
     * Stems stay out, as on 1.21.11 where their names read as tree stems.
     */
    private static final Set<String> LEGACY_PLANTS = new HashSet<String>(Arrays.asList(
            "tallgrass", "double_plant", "deadbush", "red_flower", "yellow_flower", "sapling", "wheat", "carrots",
            "potatoes", "beetroots"));

    private VertexTags() {
    }

    /**
     * Classifies a 1.21.11 block by registry path; {@code flowerOrCrop} is true for blocks in the flower or crop
     * tags and for crop blocks.
     */
    public static Kind classifyModern(String path, boolean flowerOrCrop) {
        if (path.endsWith("_leaves")) {
            return Kind.LEAVES;
        }
        if (path.equals("vine")) {
            return Kind.VINE;
        }
        if ((path.endsWith("_log") || path.endsWith("_stem")) && !path.startsWith("stripped_")) {
            return Kind.LOG;
        }
        return flowerOrCrop || path.endsWith("_sapling") || MODERN_PLANTS.contains(path) ? Kind.PLANT : Kind.NONE;
    }

    /** Classifies a 1.8.9 or 1.12.2 block by registry path. */
    public static Kind classifyLegacy(String path) {
        if (path.equals("leaves") || path.equals("leaves2")) {
            return Kind.LEAVES;
        }
        if (path.equals("vine")) {
            return Kind.VINE;
        }
        if (path.equals("log") || path.equals("log2")) {
            return Kind.LOG;
        }
        return LEGACY_PLANTS.contains(path) ? Kind.PLANT : Kind.NONE;
    }

    /** Whether the foliage settings sway this kind: logs only bend with Trees, leaves and vines with Leaves. */
    public static boolean sways(Kind kind) {
        switch (kind) {
            case LEAVES:
            case VINE:
                return TerrainMaterials.tagsLeaves();
            case PLANT:
                return TerrainMaterials.tagsPlants();
            case LOG:
                return TerrainMaterials.tagsTrees();
            default:
                return false;
        }
    }

    /** Blocks around the one being tagged, at offsets from it. */
    public interface Neighborhood {
        Kind kind(int dx, int dy, int dz);

        boolean isAir(int dx, int dy, int dz);

        /** Leaves that grew with a tree; leaves a player placed do not decay. */
        boolean isDecayableLeaves(int dx, int dy, int dz);
    }

    /**
     * How far leaves or a log sit above the base of the natural tree they belong to, in blocks; -1 when they are
     * not part of one. A log counts when the top of its column wears natural leaves, so log buildings stay still;
     * leaves count when a log stands below them with only air and leaves between.
     */
    public static float treeHeight(Kind kind, Neighborhood blocks) {
        int cursor = 0;
        int above = 0;
        if (kind == Kind.LEAVES) {
            if (!blocks.isDecayableLeaves(0, 0, 0)) {
                return -1f;
            }
            boolean onLog = false;
            while (above < TREE_REACH) {
                cursor--;
                above++;
                Kind below = blocks.kind(0, cursor, 0);
                if (below == Kind.LOG) {
                    onLog = true;
                    break;
                }
                if (below != Kind.LEAVES && !blocks.isAir(0, cursor, 0)) {
                    return -1f;
                }
            }
            if (!onLog) {
                return -1f;
            }
        } else if (kind == Kind.LOG) {
            int top = 0;
            while (top < TREE_REACH && blocks.kind(0, top + 1, 0) == Kind.LOG) {
                top++;
            }
            if (!blocks.isDecayableLeaves(0, top + 1, 0) && !blocks.isDecayableLeaves(1, top, 0)
                    && !blocks.isDecayableLeaves(-1, top, 0) && !blocks.isDecayableLeaves(0, top, 1)
                    && !blocks.isDecayableLeaves(0, top, -1)) {
                return -1f;
            }
        } else {
            return -1f;
        }
        int below = 0;
        while (below < TREE_REACH && blocks.kind(0, cursor - 1, 0) == Kind.LOG) {
            cursor--;
            below++;
        }
        return above + below;
    }

    /**
     * The foliage code for a vertex at {@code vertexY}, or -1 to leave it untagged. {@code blockY} is the bottom
     * of the block in the same frame, {@code treeHeight} comes from {@link #treeHeight} (or -1), and {@code upper}
     * marks the top half of a two-block plant, which keeps bending from the bottom half's base.
     */
    public static int foliage(Kind kind, float blockY, float treeHeight, boolean upper, float vertexY) {
        float rise = clamp(vertexY - blockY, 0f, 1f);
        if (treeHeight >= 0f) {
            float height = treeHeight + rise;
            return kind == Kind.LOG ? TREE_LOG + clamp(Math.round(height * 2f), 0, 49)
                    : TREE_LEAVES + clamp(Math.round(height * 4f), 0, 97);
        }
        if (kind == Kind.LEAVES) {
            return LEAVES;
        }
        if (kind == Kind.VINE) {
            return VINE;
        }
        float bend = upper ? 1f + rise * 0.8f : rise;
        return bend < 0.001f ? -1 : PLANT + clamp(Math.round(bend * 50f), 0, 90);
    }

    /** The water code for a fluid block: hidden droplet water, a falling column, still or flowing water. */
    public static int water(boolean volumetric, boolean falling, double flowX, double flowZ) {
        if (volumetric) {
            return VOLUMETRIC_WATER;
        }
        if (falling) {
            return FALLING_WATER;
        }
        if (flowX == 0 && flowZ == 0) {
            return STILL_WATER;
        }
        return FLOWING_WATER + ((int) Math.round(Math.atan2(flowZ, flowX) * 32 / (Math.PI * 2)) & 31);
    }

    /** The ARGB or ABGR color with its alpha byte replaced by the tag. */
    public static int withTag(int color, int tag) {
        return color & 0x00FFFFFF | tag << 24;
    }

    static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
