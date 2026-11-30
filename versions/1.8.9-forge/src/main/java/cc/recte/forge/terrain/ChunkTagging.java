package cc.recte.forge.terrain;

import cc.recte.module.impl.RealisticWater;
import cc.recte.module.impl.terrain.BlockTagger;
import cc.recte.module.impl.terrain.TerrainMaterials;
import cc.recte.module.impl.terrain.VertexTags;
import cc.recte.module.impl.world.EnabledModules;
import net.minecraft.block.Block;
import net.minecraft.block.BlockDoublePlant;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.VertexFormat;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.world.IBlockAccess;

import java.nio.ByteBuffer;

/**
 * Writes material tags into the alpha byte of the vertices a chunk rebuild just added for one block. The layer
 * buffers hold chunk-relative positions; 1.8.9 blocks know their bounds but not their collision shape without a
 * World, so snow tops follow the rendered bounds and only full cubes pin snowy corners.
 */
public final class ChunkTagging {
    private static final ThreadLocal<BlockTagger> TAGGERS = ThreadLocal.withInitial(BlockTagger::new);

    private ChunkTagging() {
    }

    /** After the block's quads went into the buffer, starting at vertex {@code first}. */
    public static void tag(IBlockState state, BlockPos pos, IBlockAccess world, WorldRenderer buffer, int first) {
        int last = buffer.getVertexCount();
        if (last == first) {
            return;
        }
        Block block = state.getBlock();
        if (block.getMaterial() == Material.water) {
            if (TerrainMaterials.tagsWater()) {
                writeAll(buffer, first, last, waterCode(state, pos, world));
            }
            return;
        }
        if (!TerrainMaterials.tagsSnow() && !TerrainMaterials.tagsFoliage()) {
            return;
        }
        BlockTagger tagger = TAGGERS.get();
        tagger.clear();
        float y = pos.getY() & 15;
        if (TerrainMaterials.tagsSnow() && block.getMaterial().blocksMovement()) {
            prepareSnow(tagger, block, pos, world, pos.getX() & 15, y, pos.getZ() & 15);
        }
        if (TerrainMaterials.tagsFoliage()) {
            prepareFoliage(tagger, state, pos, world, y);
        }
        if (!tagger.isSet()) {
            return;
        }
        ByteBuffer data = buffer.getByteBuffer();
        VertexFormat format = buffer.getVertexFormat();
        int stride = format.getNextOffset();
        int alpha = format.getColorOffset() + 3;
        for (int vertex = first; vertex < last; vertex++) {
            int base = vertex * stride;
            int code = tagger.tag(0xFFFFFFFF, data.getFloat(base), data.getFloat(base + 4), data.getFloat(base + 8))
                    >>> 24;
            if (code != 0xFF) {
                data.put(base + alpha, (byte) code);
            }
        }
    }

    private static void prepareSnow(BlockTagger tagger, Block block, BlockPos pos, IBlockAccess world, float x,
                                    float y, float z) {
        // The block renderer set these bounds for this block on this thread a moment ago.
        float top = (float) block.getBlockBoundsMaxY();
        BlockPos above = pos.up();
        boolean covered = world.getBlockState(above).getBlock().isSideSolid(world, above, EnumFacing.DOWN);
        tagger.snow(x, z, covered ? Float.POSITIVE_INFINITY : y + top, true);
        if (covered) {
            return;
        }
        for (int dy = 0; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if ((dx != 0 || dy != 0 || dz != 0) && dy <= top + BlockTagger.PIN_REACH && dy + 1 > top + 0.001
                            && world.getBlockState(pos.add(dx, dy, dz)).getBlock().isFullCube()) {
                        tagger.blocker(dx, dz, dx + 1, dz + 1);
                    }
                }
            }
        }
    }

    private static void prepareFoliage(BlockTagger tagger, IBlockState state, BlockPos pos, IBlockAccess world,
                                       float y) {
        VertexTags.Kind kind = classify(state);
        if (kind == VertexTags.Kind.NONE || !VertexTags.sways(kind)) {
            return;
        }
        float height = TerrainMaterials.tagsTrees() && (kind == VertexTags.Kind.LOG || kind == VertexTags.Kind.LEAVES)
                ? VertexTags.treeHeight(kind, new Neighborhood(world, pos)) : -1f;
        // Logs only sway as part of a natural tree.
        if (kind == VertexTags.Kind.LOG && height < 0f) {
            return;
        }
        boolean upper = state.getProperties().containsKey(BlockDoublePlant.HALF)
                && state.getValue(BlockDoublePlant.HALF) == BlockDoublePlant.EnumBlockHalf.UPPER;
        tagger.foliage(kind, y, height, upper);
    }

    private static int waterCode(IBlockState state, BlockPos pos, IBlockAccess world) {
        RealisticWater water = EnabledModules.get(RealisticWater.class);
        boolean volumetric = water != null && water.volumetricActive()
                && water.droplets().isVolumetric(pos.getX(), pos.getY(), pos.getZ());
        boolean falling = state.getValue(BlockLiquid.LEVEL) >= 8;
        if (volumetric || falling) {
            return VertexTags.water(volumetric, falling, 0, 0);
        }
        double angle = BlockLiquid.getFlowDirection(world, pos, Material.water);
        if (angle < -999) {
            return VertexTags.STILL_WATER;
        }
        // getFlowDirection answers the flow's angle from +X less a quarter turn.
        double flow = angle + Math.PI / 2;
        return VertexTags.water(false, false, Math.cos(flow), Math.sin(flow));
    }

    private static void writeAll(WorldRenderer buffer, int first, int last, int code) {
        ByteBuffer data = buffer.getByteBuffer();
        VertexFormat format = buffer.getVertexFormat();
        int stride = format.getNextOffset();
        int alpha = format.getColorOffset() + 3;
        for (int vertex = first; vertex < last; vertex++) {
            data.put(vertex * stride + alpha, (byte) code);
        }
    }

    static VertexTags.Kind classify(IBlockState state) {
        return VertexTags.classifyLegacy(Block.blockRegistry.getNameForObject(state.getBlock()).getResourcePath());
    }

    static boolean isDecayableLeaves(IBlockState state) {
        return state.getBlock() instanceof BlockLeaves && state.getValue(BlockLeaves.DECAYABLE);
    }

    private static final class Neighborhood implements VertexTags.Neighborhood {
        private final IBlockAccess world;
        private final BlockPos pos;

        Neighborhood(IBlockAccess world, BlockPos pos) {
            this.world = world;
            this.pos = pos.getImmutable();
        }

        @Override
        public VertexTags.Kind kind(int dx, int dy, int dz) {
            return classify(world.getBlockState(pos.add(dx, dy, dz)));
        }

        @Override
        public boolean isAir(int dx, int dy, int dz) {
            return world.getBlockState(pos.add(dx, dy, dz)).getBlock().getMaterial() == Material.air;
        }

        @Override
        public boolean isDecayableLeaves(int dx, int dy, int dz) {
            return ChunkTagging.isDecayableLeaves(world.getBlockState(pos.add(dx, dy, dz)));
        }
    }
}
