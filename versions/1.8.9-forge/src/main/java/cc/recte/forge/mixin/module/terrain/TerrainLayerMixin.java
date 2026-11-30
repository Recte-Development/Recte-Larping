package cc.recte.forge.mixin.module.terrain;

import cc.recte.forge.terrain.TerrainRenderer;
import cc.recte.module.impl.terrain.TerrainMaterials;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.entity.Entity;
import net.minecraft.util.EnumWorldBlockLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws chunk layers through the terrain material programs, and reloads the chunk renderers when the vertex tags
 * meshes should carry changed, where No Block Rotation checks its own reload.
 */
@Mixin(RenderGlobal.class)
public abstract class TerrainLayerMixin {
    @Unique
    private int recte$terrain$meshGeneration;

    @Shadow
    public abstract void loadRenderers();

    @Inject(method = "renderBlockLayer(Lnet/minecraft/util/EnumWorldBlockLayer;)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ChunkRenderContainer;renderChunkLayer(Lnet/minecraft/util/EnumWorldBlockLayer;)V"))
    private void recte$terrain$beginLayer(EnumWorldBlockLayer layer, CallbackInfo ci) {
        TerrainRenderer.beginLayer(layer);
    }

    @Inject(method = "renderBlockLayer(Lnet/minecraft/util/EnumWorldBlockLayer;)V", at = @At(value = "INVOKE",
            shift = At.Shift.AFTER,
            target = "Lnet/minecraft/client/renderer/ChunkRenderContainer;renderChunkLayer(Lnet/minecraft/util/EnumWorldBlockLayer;)V"))
    private void recte$terrain$endLayer(EnumWorldBlockLayer layer, CallbackInfo ci) {
        TerrainRenderer.endLayer();
    }

    @Inject(method = "loadRenderers", at = @At("HEAD"))
    private void recte$terrain$recordMeshes(CallbackInfo ci) {
        recte$terrain$meshGeneration = TerrainMaterials.meshGeneration();
    }

    @Inject(method = "setupTerrain", at = @At("HEAD"))
    private void recte$terrain$reloadRetaggedMeshes(Entity viewEntity, double partialTicks, ICamera camera,
                                                    int frameCount, boolean playerSpectator, CallbackInfo ci) {
        if (TerrainMaterials.meshGeneration() != recte$terrain$meshGeneration) {
            loadRenderers();
        }
    }
}
