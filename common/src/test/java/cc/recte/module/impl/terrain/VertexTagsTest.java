package cc.recte.module.impl.terrain;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class VertexTagsTest {
    @Test
    void classifiesModernBlocksByName() {
        assertEquals(VertexTags.Kind.LEAVES, VertexTags.classifyModern("oak_leaves", false));
        assertEquals(VertexTags.Kind.VINE, VertexTags.classifyModern("vine", false));
        assertEquals(VertexTags.Kind.LOG, VertexTags.classifyModern("spruce_log", false));
        assertEquals(VertexTags.Kind.LOG, VertexTags.classifyModern("crimson_stem", false));
        assertEquals(VertexTags.Kind.NONE, VertexTags.classifyModern("stripped_oak_log", false));
        assertEquals(VertexTags.Kind.PLANT, VertexTags.classifyModern("short_grass", false));
        assertEquals(VertexTags.Kind.PLANT, VertexTags.classifyModern("birch_sapling", false));
        assertEquals(VertexTags.Kind.PLANT, VertexTags.classifyModern("poppy", true));
        assertEquals(VertexTags.Kind.NONE, VertexTags.classifyModern("stone", false));
    }

    @Test
    void classifiesLegacyBlocksByName() {
        assertEquals(VertexTags.Kind.LEAVES, VertexTags.classifyLegacy("leaves2"));
        assertEquals(VertexTags.Kind.LOG, VertexTags.classifyLegacy("log"));
        assertEquals(VertexTags.Kind.VINE, VertexTags.classifyLegacy("vine"));
        assertEquals(VertexTags.Kind.PLANT, VertexTags.classifyLegacy("tallgrass"));
        assertEquals(VertexTags.Kind.PLANT, VertexTags.classifyLegacy("double_plant"));
        assertEquals(VertexTags.Kind.NONE, VertexTags.classifyLegacy("pumpkin_stem"));
        assertEquals(VertexTags.Kind.NONE, VertexTags.classifyLegacy("reeds"));
    }

    @Test
    void foliageCodesCarryHeightsAndBend() {
        // Tree leaves two blocks above the base, vertex at the block's top: 2 + 3 * 4.
        assertEquals(14, VertexTags.foliage(VertexTags.Kind.LEAVES, 5f, 2f, false, 6f));
        // A log one block up, vertex at its middle: 100 + round(1.5 * 2).
        assertEquals(103, VertexTags.foliage(VertexTags.Kind.LOG, 5f, 1f, false, 5.5f));
        assertEquals(VertexTags.LEAVES, VertexTags.foliage(VertexTags.Kind.LEAVES, 5f, -1f, false, 5f));
        assertEquals(VertexTags.VINE, VertexTags.foliage(VertexTags.Kind.VINE, 5f, -1f, false, 5f));
        // Plants bend from their base: the bottom vertices stay untagged, the top bends fully.
        assertEquals(-1, VertexTags.foliage(VertexTags.Kind.PLANT, 5f, -1f, false, 5f));
        assertEquals(200, VertexTags.foliage(VertexTags.Kind.PLANT, 5f, -1f, false, 6f));
        // The upper half of a tall plant continues from the lower half's bend.
        assertEquals(220, VertexTags.foliage(VertexTags.Kind.PLANT, 6f, -1f, true, 6.5f));
    }

    @Test
    void tallTreesClampToTheirRanges() {
        assertEquals(99, VertexTags.foliage(VertexTags.Kind.LEAVES, 0f, 40f, false, 1f));
        assertEquals(149, VertexTags.foliage(VertexTags.Kind.LOG, 0f, 40f, false, 1f));
    }

    @Test
    void waterCodesTellKindsAndFlowDirection() {
        assertEquals(VertexTags.VOLUMETRIC_WATER, VertexTags.water(true, true, 1, 0));
        assertEquals(VertexTags.FALLING_WATER, VertexTags.water(false, true, 1, 0));
        assertEquals(VertexTags.STILL_WATER, VertexTags.water(false, false, 0, 0));
        assertEquals(192, VertexTags.water(false, false, 1, 0));
        assertEquals(200, VertexTags.water(false, false, 0, 1));
        assertEquals(208, VertexTags.water(false, false, -1, 0));
        assertEquals(216, VertexTags.water(false, false, 0, -1));
    }

    @Test
    void tagsReplaceOnlyTheAlphaByte() {
        assertEquals(0xFC123456, VertexTags.withTag(0xFF123456, VertexTags.SNOW_TOP));
    }

    @Test
    void naturalTreesMeasureFromTheirBase() {
        Grid tree = new Grid();
        for (int y = 0; y < 4; y++) {
            tree.put(0, y, 0, VertexTags.Kind.LOG);
        }
        tree.leaves(0, 4, 0, true);
        tree.leaves(0, 5, 0, true);

        assertEquals(3f, VertexTags.treeHeight(VertexTags.Kind.LOG, tree.at(0, 3, 0)));
        assertEquals(0f, VertexTags.treeHeight(VertexTags.Kind.LOG, tree.at(0, 0, 0)));
        assertEquals(5f, VertexTags.treeHeight(VertexTags.Kind.LEAVES, tree.at(0, 5, 0)));
    }

    @Test
    void logBuildingsAndPlacedLeavesStayStill() {
        Grid building = new Grid();
        building.put(0, 0, 0, VertexTags.Kind.LOG);
        building.put(0, 1, 0, VertexTags.Kind.LOG);
        assertEquals(-1f, VertexTags.treeHeight(VertexTags.Kind.LOG, building.at(0, 0, 0)));

        Grid hedge = new Grid();
        hedge.put(0, 0, 0, VertexTags.Kind.LOG);
        hedge.leaves(0, 1, 0, false);
        assertEquals(-1f, VertexTags.treeHeight(VertexTags.Kind.LEAVES, hedge.at(0, 1, 0)));

        Grid roof = new Grid();
        roof.put(0, 0, 0, VertexTags.Kind.LOG);
        roof.solid(0, 1, 0);
        roof.leaves(0, 2, 0, true);
        assertEquals(-1f, VertexTags.treeHeight(VertexTags.Kind.LEAVES, roof.at(0, 2, 0)));
    }

    /** A sparse world of block kinds; anything not set is air. */
    private static final class Grid {
        private final Map<String, VertexTags.Kind> kinds = new HashMap<String, VertexTags.Kind>();
        private final Map<String, Boolean> decayable = new HashMap<String, Boolean>();

        void put(int x, int y, int z, VertexTags.Kind kind) {
            kinds.put(key(x, y, z), kind);
        }

        void leaves(int x, int y, int z, boolean natural) {
            put(x, y, z, VertexTags.Kind.LEAVES);
            decayable.put(key(x, y, z), natural);
        }

        void solid(int x, int y, int z) {
            put(x, y, z, VertexTags.Kind.NONE);
        }

        VertexTags.Neighborhood at(int x, int y, int z) {
            return new VertexTags.Neighborhood() {
                @Override
                public VertexTags.Kind kind(int dx, int dy, int dz) {
                    VertexTags.Kind kind = kinds.get(key(x + dx, y + dy, z + dz));
                    return kind == null ? VertexTags.Kind.NONE : kind;
                }

                @Override
                public boolean isAir(int dx, int dy, int dz) {
                    return !kinds.containsKey(key(x + dx, y + dy, z + dz));
                }

                @Override
                public boolean isDecayableLeaves(int dx, int dy, int dz) {
                    Boolean natural = decayable.get(key(x + dx, y + dy, z + dz));
                    return natural != null && natural;
                }
            };
        }

        private static String key(int x, int y, int z) {
            return x + "," + y + "," + z;
        }
    }
}
