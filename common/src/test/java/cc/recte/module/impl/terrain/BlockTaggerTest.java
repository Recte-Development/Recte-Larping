package cc.recte.module.impl.terrain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BlockTaggerTest {
    private static final int WHITE = 0xFFFFFFFF;

    @Test
    void snowTagsTopSideAndPinnedCorners() {
        BlockTagger tagger = new BlockTagger();
        tagger.snow(3f, 7f, 5f, true);
        // A wall stands beside the block's +x edge.
        tagger.blocker(1, 0, 2, 1);

        assertEquals(VertexTags.SNOW_TOP, tagger.tag(WHITE, 3f, 5f, 7f) >>> 24);
        assertEquals(VertexTags.SNOW_PINNED, tagger.tag(WHITE, 4f, 5f, 8f) >>> 24);
        assertEquals(VertexTags.SNOW_SIDE, tagger.tag(WHITE, 3f, 4f, 7f) >>> 24);
    }

    @Test
    void coveredBlocksOnlyGetSideSnow() {
        BlockTagger tagger = new BlockTagger();
        tagger.snow(0f, 0f, Float.POSITIVE_INFINITY, true);

        assertEquals(VertexTags.SNOW_SIDE, tagger.tag(WHITE, 0f, 1f, 0f) >>> 24);
    }

    @Test
    void foliageWinsOverSnowAndPlantBasesKeepTheirColor() {
        BlockTagger tagger = new BlockTagger();
        tagger.snow(0f, 0f, 1f, false);
        tagger.foliage(VertexTags.Kind.PLANT, 0f, -1f, false);

        assertEquals(WHITE, tagger.tag(WHITE, 0f, 0f, 0f));
        assertEquals(200, tagger.tag(WHITE, 0f, 1f, 0f) >>> 24);
    }

    @Test
    void clearedTaggerLeavesVerticesUntouched() {
        BlockTagger tagger = new BlockTagger();
        tagger.snow(0f, 0f, 1f, true);
        tagger.clear();

        assertEquals(WHITE, tagger.tag(WHITE, 0f, 1f, 0f));
    }

    @Test
    void onlySkyLitSolidTopsAreSubdivided() {
        BlockTagger tagger = new BlockTagger();
        tagger.snow(0f, 0f, 2f, true);
        float[] top = {1f, 1f, 1f, 1f};
        float[] side = {0f, 1f, 1f, 0f};
        float[] low = {0f, 0f, 0f, 0f};

        assertEquals(TerrainMaterials.snowCells(), tagger.snowCells(1f, top, false, 240));
        assertEquals(TerrainMaterials.snowCells(), tagger.snowCells(1f, side, false, 240));
        assertEquals(0, tagger.snowCells(1f, low, false, 240));
        assertEquals(0, tagger.snowCells(1f, top, true, 240));
        assertEquals(0, tagger.snowCells(1f, top, false, 200));

        tagger.snow(0f, 0f, 2f, false);
        assertEquals(0, tagger.snowCells(1f, top, false, 240));
    }
}
