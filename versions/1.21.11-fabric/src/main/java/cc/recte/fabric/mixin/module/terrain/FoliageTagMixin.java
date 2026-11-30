package cc.recte.fabric.mixin.module.terrain;

import cc.recte.fabric.terrain.ChunkTagging;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.block.model.BlockModelPart;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/** Sets the foliage and snow tags of each block while the section compiler meshes it. */
@Mixin(SectionCompiler.class)
public abstract class FoliageTagMixin {
    @WrapOperation(method = "compile", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/block/BlockRenderDispatcher;renderBatched(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/BlockAndTintGetter;Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;ZLjava/util/List;)V"))
    private void recte$terrain$tagBlock(BlockRenderDispatcher dispatcher, BlockState state, BlockPos pos,
                                        BlockAndTintGetter level, PoseStack pose, VertexConsumer consumer,
                                        boolean checkSides, List<BlockModelPart> parts, Operation<Void> original) {
        float y = pos.getY() & 15;
        if (!ChunkTagging.prepareBlock(state, pos.getX() & 15, y, pos.getZ() & 15, level, pos)) {
            original.call(dispatcher, state, pos, level, pose, consumer, checkSides, parts);
            return;
        }
        try {
            original.call(dispatcher, state, pos, level, pose, ChunkTagging.output(consumer, y), checkSides, parts);
        } finally {
            ChunkTagging.clearBlock();
        }
    }
}
