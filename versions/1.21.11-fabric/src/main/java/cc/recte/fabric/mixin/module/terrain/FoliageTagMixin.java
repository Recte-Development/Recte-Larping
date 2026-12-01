package cc.recte.fabric.mixin.module.terrain;

import cc.recte.fabric.terrain.ChunkTagging;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.renderer.SectionBufferBuilderPack;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.block.model.BlockModelPart;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/**
 * Sets the foliage and snow tags of each block while the section compiler meshes it. The tags are set where the
 * compiler reads each block, so they apply whether vanilla or Fabric's Indigo renderer, which meshes model blocks
 * itself, writes the block's vertices.
 */
@Mixin(SectionCompiler.class)
public abstract class FoliageTagMixin {
    @WrapMethod(method = "compile")
    private SectionCompiler.Results recte$terrain$untagAfterwards(SectionPos section, RenderSectionRegion region,
                                                                  VertexSorting sorting, SectionBufferBuilderPack buffers,
                                                                  Operation<SectionCompiler.Results> original) {
        try {
            return original.call(section, region, sorting, buffers);
        } finally {
            ChunkTagging.clearBlock();
        }
    }

    @WrapOperation(method = "compile", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/chunk/RenderSectionRegion;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState recte$terrain$tagBlock(RenderSectionRegion region, BlockPos pos, Operation<BlockState> original) {
        BlockState state = original.call(region, pos);
        ChunkTagging.prepareBlock(state, pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15, region, pos);
        return state;
    }

    /** Vanilla meshing only: snowy tops are split into cells for drift relief. */
    @WrapOperation(method = "compile", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/block/BlockRenderDispatcher;renderBatched(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/BlockAndTintGetter;Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;ZLjava/util/List;)V"))
    private void recte$terrain$splitSnowyTops(BlockRenderDispatcher dispatcher, BlockState state, BlockPos pos,
                                              BlockAndTintGetter level, PoseStack pose, VertexConsumer consumer,
                                              boolean checkSides, List<BlockModelPart> parts, Operation<Void> original) {
        original.call(dispatcher, state, pos, level, pose, ChunkTagging.output(consumer, pos.getY() & 15), checkSides,
                parts);
    }
}
