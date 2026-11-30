package cc.recte.fabric.terrain;

import cc.recte.module.impl.RealisticWater;
import cc.recte.module.impl.terrain.BlockTagger;
import cc.recte.module.impl.terrain.TerrainMaterials;
import cc.recte.module.impl.terrain.VertexTags;
import cc.recte.module.impl.world.EnabledModules;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Material tags for the block or fluid a chunk-meshing thread is writing, read by the vertex hooks. Positions are
 * section-relative, as the section compiler writes them.
 */
public final class ChunkTagging {
    private static final ThreadLocal<BlockTagger> BLOCK = ThreadLocal.withInitial(BlockTagger::new);
    /** The fluid's water code, or -1. */
    private static final ThreadLocal<int[]> WATER = ThreadLocal.withInitial(() -> new int[]{-1});

    private ChunkTagging() {
    }

    public static BlockTagger tagger() {
        return BLOCK.get();
    }

    /**
     * Sets the tags of a block about to be meshed at section-relative x, y, z; false when no module tags blocks,
     * so there is nothing to clear afterwards.
     */
    public static boolean prepareBlock(BlockState state, float x, float y, float z, BlockGetter level, BlockPos pos) {
        boolean snow = TerrainMaterials.tagsSnow();
        boolean foliage = TerrainMaterials.tagsFoliage();
        if (!snow && !foliage) {
            return false;
        }
        BlockTagger tagger = BLOCK.get();
        tagger.clear();
        if (snow && state.getFluidState().isEmpty()) {
            prepareSnow(tagger, state, x, y, z, level, pos);
        }
        if (foliage) {
            VertexTags.Kind kind = classify(state);
            if (kind != VertexTags.Kind.NONE && VertexTags.sways(kind)) {
                float height = TerrainMaterials.tagsTrees()
                        && (kind == VertexTags.Kind.LOG || kind == VertexTags.Kind.LEAVES)
                        ? VertexTags.treeHeight(kind, new Neighborhood(level, pos)) : -1f;
                // Logs only sway as part of a natural tree.
                if (kind != VertexTags.Kind.LOG || height >= 0f) {
                    boolean upper = state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                            && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER;
                    tagger.foliage(kind, y, height, upper);
                }
            }
        }
        return true;
    }

    /** Where a prepared block's quads go: through a splitter into snow cells when it has an uncovered snowy top. */
    public static VertexConsumer output(VertexConsumer consumer, float blockY) {
        BlockTagger tagger = BLOCK.get();
        return tagger.snowsOnTop() ? new SnowQuadSplitter(consumer, tagger, blockY) : consumer;
    }

    public static void clearBlock() {
        BLOCK.get().clear();
    }

    private static void prepareSnow(BlockTagger tagger, BlockState state, float x, float y, float z,
                                    BlockGetter level, BlockPos pos) {
        VoxelShape shape = state.getCollisionShape(level, pos);
        if (shape.isEmpty()) {
            return;
        }
        float top = (float) shape.max(Direction.Axis.Y);
        BlockPos above = pos.above();
        boolean covered = level.getBlockState(above).isFaceSturdy(level, above, Direction.DOWN);
        tagger.snow(x, z, covered ? Float.POSITIVE_INFINITY : y + top,
                ItemBlockRenderTypes.getChunkRenderType(state) == ChunkSectionLayer.SOLID);
        if (covered) {
            return;
        }
        for (int dy = 0; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) {
                        continue;
                    }
                    BlockPos side = pos.offset(dx, dy, dz);
                    BlockState neighbor = level.getBlockState(side);
                    if (neighbor.isAir()) {
                        continue;
                    }
                    for (AABB box : neighbor.getCollisionShape(level, side).toAabbs()) {
                        if (dy + box.minY <= top + BlockTagger.PIN_REACH && dy + box.maxY > top + 0.001) {
                            tagger.blocker(box.minX + dx, box.minZ + dz, box.maxX + dx, box.maxZ + dz);
                        }
                    }
                }
            }
        }
    }

    /** Sets the water code of a fluid about to be meshed; false when Realistic Water is off. */
    public static boolean prepareFluid(BlockGetter level, BlockPos pos, FluidState fluid) {
        if (!TerrainMaterials.tagsWater()) {
            return false;
        }
        int code = -1;
        if (fluid.is(FluidTags.WATER)) {
            RealisticWater water = EnabledModules.get(RealisticWater.class);
            boolean volumetric = water != null && water.volumetricActive()
                    && water.droplets().isVolumetric(pos.getX(), pos.getY(), pos.getZ());
            boolean falling = !fluid.isSource() && fluid.hasProperty(FlowingFluid.FALLING)
                    && fluid.getValue(FlowingFluid.FALLING);
            Vec3 flow = volumetric || falling ? Vec3.ZERO : fluid.getFlow(level, pos);
            code = VertexTags.water(volumetric, falling, flow.x, flow.z);
        }
        WATER.get()[0] = code;
        return true;
    }

    public static void clearFluid() {
        WATER.get()[0] = -1;
    }

    /** The alpha a fluid vertex is written with; a half step up keeps the byte conversion on the code. */
    public static float waterAlpha(float alpha) {
        int code = WATER.get()[0];
        return code < 0 ? alpha : (code + 0.5f) / 255f;
    }

    static VertexTags.Kind classify(BlockState state) {
        String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        boolean flowerOrCrop = state.is(BlockTags.FLOWERS) || state.is(BlockTags.CROPS)
                || state.getBlock() instanceof CropBlock;
        return VertexTags.classifyModern(path, flowerOrCrop);
    }

    static boolean isDecayableLeaves(BlockState state) {
        return classify(state) == VertexTags.Kind.LEAVES && (!state.hasProperty(BlockStateProperties.PERSISTENT)
                || !state.getValue(BlockStateProperties.PERSISTENT));
    }

    private static final class Neighborhood implements VertexTags.Neighborhood {
        private final BlockGetter level;
        private final BlockPos pos;
        private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        Neighborhood(BlockGetter level, BlockPos pos) {
            this.level = level;
            this.pos = pos;
        }

        private BlockState at(int dx, int dy, int dz) {
            return level.getBlockState(cursor.setWithOffset(pos, dx, dy, dz));
        }

        @Override
        public VertexTags.Kind kind(int dx, int dy, int dz) {
            return classify(at(dx, dy, dz));
        }

        @Override
        public boolean isAir(int dx, int dy, int dz) {
            return at(dx, dy, dz).isAir();
        }

        @Override
        public boolean isDecayableLeaves(int dx, int dy, int dz) {
            return ChunkTagging.isDecayableLeaves(at(dx, dy, dz));
        }
    }
}
