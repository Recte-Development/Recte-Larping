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
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.vertex.VertexFormat;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

import java.nio.ByteBuffer;

/**
 * Writes material tags into the alpha byte of the vertices a chunk rebuild just added for one block. The layer
 * buffers hold chunk-relative positions. 1.12.2 blocks report one collision box each, so snow follows that box's
 * top and neighbors' boxes pin snowy corners.
 */
public final class ChunkTagging {
    private static final ThreadLocal<BlockTagger> TAGGERS = ThreadLocal.withInitial(BlockTagger::new);

    private ChunkTagging() {
    }

    /** After the block's quads went into the buffer, starting at vertex {@code first}. */
    public static void tag(IBlockState state, BlockPos pos, IBlockAccess world, BufferBuilder buffer, int first) {
        int last = buffer.getVertexCount();
        if (last == first) {
            return;
        }
        if (state.getMaterial() == Material.WATER) {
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
        if (TerrainMaterials.tagsSnow()) {
            prepareSnow(tagger, state, pos, world, pos.getX() & 15, y, pos.getZ() & 15);
        }
        if (TerrainMaterials.tagsFoliage()) {
            prepareFoliage(tagger, state, pos, world, y);
        }
        if (!tagger.isSet()) {
            return;
        }
        ByteBuffer data = buffer.getByteBuffer();
        VertexFormat format = buffer.getVertexFormat();
        int stride = format.getSize();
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

    private static void prepareSnow(BlockTagger tagger, IBlockState state, BlockPos pos, IBlockAccess world, float x,
                                    float y, float z) {
        AxisAlignedBB box = state.getCollisionBoundingBox(world, pos);
        if (box == Block.NULL_AABB) {
            return;
        }
        float top = (float) box.maxY;
        BlockPos above = pos.up();
        boolean covered = world.getBlockState(above).isSideSolid(world, above, EnumFacing.DOWN);
        tagger.snow(x, z, covered ? Float.POSITIVE_INFINITY : y + top, true);
        if (covered) {
            return;
        }
        for (int dy = 0; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) {
                        continue;
                    }
                    BlockPos side = pos.add(dx, dy, dz);
                    AxisAlignedBB neighbor = world.getBlockState(side).getCollisionBoundingBox(world, side);
                    if (neighbor != Block.NULL_AABB && dy + neighbor.minY <= top + BlockTagger.PIN_REACH
                            && dy + neighbor.maxY > top + 0.001) {
                        tagger.blocker(neighbor.minX + dx, neighbor.minZ + dz, neighbor.maxX + dx, neighbor.maxZ + dz);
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
        float angle = BlockLiquid.getSlopeAngle(world, pos, Material.WATER, state);
        if (angle < -999) {
            return VertexTags.STILL_WATER;
        }
        // getSlopeAngle answers the flow's angle from +X less a quarter turn.
        double flow = angle + Math.PI / 2;
        return VertexTags.water(false, false, Math.cos(flow), Math.sin(flow));
    }

    private static void writeAll(BufferBuilder buffer, int first, int last, int code) {
        ByteBuffer data = buffer.getByteBuffer();
        VertexFormat format = buffer.getVertexFormat();
        int stride = format.getSize();
        int alpha = format.getColorOffset() + 3;
        for (int vertex = first; vertex < last; vertex++) {
            data.put(vertex * stride + alpha, (byte) code);
        }
    }

    static VertexTags.Kind classify(IBlockState state) {
        return VertexTags.classifyLegacy(Block.REGISTRY.getNameForObject(state.getBlock()).getPath());
    }

    static boolean isDecayableLeaves(IBlockState state) {
        return state.getBlock() instanceof BlockLeaves && state.getValue(BlockLeaves.DECAYABLE);
    }

    private static final class Neighborhood implements VertexTags.Neighborhood {
        private final IBlockAccess world;
        private final BlockPos pos;

        Neighborhood(IBlockAccess world, BlockPos pos) {
            this.world = world;
            this.pos = pos.toImmutable();
        }

        @Override
        public VertexTags.Kind kind(int dx, int dy, int dz) {
            return classify(world.getBlockState(pos.add(dx, dy, dz)));
        }

        @Override
        public boolean isAir(int dx, int dy, int dz) {
            return world.getBlockState(pos.add(dx, dy, dz)).getMaterial() == Material.AIR;
        }

        @Override
        public boolean isDecayableLeaves(int dx, int dy, int dz) {
            return ChunkTagging.isDecayableLeaves(world.getBlockState(pos.add(dx, dy, dz)));
        }
    }
}
