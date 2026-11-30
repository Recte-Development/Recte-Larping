package cc.recte.forge.mixin.module.terrain;

import cc.recte.forge.terrain.ChunkTagging;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.BlockRendererDispatcher;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Tags the vertices each block adds to its layer while a chunk rebuilds. */
@Mixin(RenderChunk.class)
public abstract class ChunkTagMixin {
    @Redirect(method = "rebuildChunk", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/BlockRendererDispatcher;renderBlock(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/client/renderer/BufferBuilder;)Z"))
    private boolean recte$terrain$tagBlock(BlockRendererDispatcher dispatcher, IBlockState state, BlockPos pos,
                                           IBlockAccess world, BufferBuilder buffer) {
        int first = buffer.getVertexCount();
        boolean drawn = dispatcher.renderBlock(state, pos, world, buffer);
        if (drawn) {
            ChunkTagging.tag(state, pos, world, buffer, first);
        }
        return drawn;
    }
}
