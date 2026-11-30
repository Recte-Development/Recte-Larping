package cc.recte.fabric.mixin.module.terrain;

import cc.recte.fabric.terrain.TerrainRenderer;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderPass;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Draws chunk layers through the terrain material pipelines. */
@Mixin(ChunkSectionsToRender.class)
public abstract class ChunkMaterialMixin {
    @WrapOperation(method = "renderGroup", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/systems/RenderPass;setPipeline(Lcom/mojang/blaze3d/pipeline/RenderPipeline;)V"))
    private void recte$terrain$materialPipeline(RenderPass pass, RenderPipeline pipeline, Operation<Void> original) {
        RenderPipeline chosen = TerrainRenderer.chunkPipeline(pipeline);
        original.call(pass, chosen);
        TerrainRenderer.bindChunkMaterial(pass, chosen);
    }
}
