package cc.recte.fabric.mixin.module.terrain;

import cc.recte.fabric.terrain.ChunkTagging;
import cc.recte.fabric.terrain.SodiumTerrain;
import cc.recte.module.impl.terrain.TerrainMaterials;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Snow tags for the blocks Sodium meshes: set when its BlockRenderer starts a block, written into each quad's
 * vertices just before they are buffered. Translucent blocks get none, as they keep Sodium's own program.
 */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderer", remap = false)
public abstract class SodiumSnowMeshMixin {
    @Unique
    private BlockGetter recte$terrain$level;

    @Inject(method = "prepare", at = @At("HEAD"), require = 0, remap = false)
    private void recte$terrain$start(@Coerce Object buffers, @Coerce Object level, @Coerce Object collector,
                                     CallbackInfo ci) {
        recte$terrain$level = level instanceof BlockGetter getter ? getter : null;
    }

    @Inject(method = "release", at = @At("HEAD"), require = 0, remap = false)
    private void recte$terrain$finish(CallbackInfo ci) {
        recte$terrain$level = null;
        ChunkTagging.clearBlock();
    }

    @Inject(method = "renderModel", at = @At("HEAD"), require = 0, remap = false)
    private void recte$terrain$tagBlock(@Coerce Object model, BlockState state, BlockPos pos, BlockPos origin,
                                        CallbackInfo ci) {
        if (!TerrainMaterials.tagsSnow()) {
            return;
        }
        if (recte$terrain$level != null
                && ItemBlockRenderTypes.getChunkRenderType(state) != ChunkSectionLayer.TRANSLUCENT) {
            ChunkTagging.prepareBlock(state, origin.getX(), origin.getY(), origin.getZ(), recte$terrain$level, pos);
        } else {
            ChunkTagging.clearBlock();
        }
    }

    @Inject(method = "renderModel", at = @At("RETURN"), require = 0, remap = false)
    private void recte$terrain$untagBlock(CallbackInfo ci) {
        ChunkTagging.clearBlock();
    }

    @Inject(method = "bufferQuad", at = @At(value = "INVOKE",
            target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/vertex/builder/ChunkMeshBufferBuilder;push([Lnet/caffeinemc/mods/sodium/client/render/chunk/vertex/format/ChunkVertexEncoder$Vertex;I)V"),
            require = 0, remap = false)
    private void recte$terrain$tagQuad(CallbackInfo ci) {
        SodiumTerrain.tagQuad(this);
    }
}
