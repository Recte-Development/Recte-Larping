package cc.recte.fabric.mixin.module.terrain;

import cc.recte.fabric.terrain.TerrainRenderer;
import cc.recte.module.impl.terrain.TerrainMaterials;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hands the frame's camera matrices to the terrain renderer, and rebuilds chunk meshes when the vertex tags they
 * should carry changed. Checked where No Block Rotation checks its own rebuild.
 */
@Mixin(LevelRenderer.class)
public abstract class TerrainFrameMixin {
    @Shadow
    private ClientLevel level;

    @Unique
    private int recte$terrain$meshGeneration;

    @Shadow
    public abstract void allChanged();

    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void recte$terrain$beginFrame(GraphicsResourceAllocator allocator, DeltaTracker deltaTracker,
                                          boolean blockOutline, Camera camera, Matrix4f view, Matrix4f projection,
                                          Matrix4f cullProjection, GpuBufferSlice fogBuffer, Vector4f fogColor,
                                          boolean sky, CallbackInfo ci) {
        TerrainRenderer.beginFrame(view, projection);
    }

    @Inject(method = "allChanged", at = @At("HEAD"))
    private void recte$terrain$recordMeshes(CallbackInfo ci) {
        recte$terrain$meshGeneration = TerrainMaterials.meshGeneration();
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void recte$terrain$rebuildRetaggedMeshes(Camera camera, CallbackInfo ci) {
        if (level != null && TerrainMaterials.meshGeneration() != recte$terrain$meshGeneration) {
            allChanged();
        }
    }
}
