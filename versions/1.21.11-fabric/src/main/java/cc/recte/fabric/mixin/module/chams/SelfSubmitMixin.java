package cc.recte.fabric.mixin.module.chams;

import cc.recte.fabric.chams.SelfVisualsRenderer;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The local player's render state is submitted through SelfVisuals' recording collector. */
@Mixin(LevelRenderer.class)
public abstract class SelfSubmitMixin {
    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void recte$chams$fogColor(GraphicsResourceAllocator allocator, DeltaTracker deltaTracker,
                                      boolean renderBlockOutline, Camera camera, Matrix4f viewMatrix,
                                      Matrix4f projectionMatrix, Matrix4f cullProjectionMatrix, GpuBufferSlice fog,
                                      Vector4f fogColor, boolean renderSky, CallbackInfo ci) {
        SelfVisualsRenderer.fogColor(fogColor);
    }

    @WrapOperation(method = "submitEntities", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/EntityRenderDispatcher;submit("
                    + "Lnet/minecraft/client/renderer/entity/state/EntityRenderState;"
                    + "Lnet/minecraft/client/renderer/state/CameraRenderState;DDDLcom/mojang/blaze3d/vertex/PoseStack;"
                    + "Lnet/minecraft/client/renderer/SubmitNodeCollector;)V"))
    private void recte$chams$submitSelf(EntityRenderDispatcher dispatcher, EntityRenderState state,
                                        CameraRenderState camera, double x, double y, double z, PoseStack poseStack,
                                        SubmitNodeCollector collector, Operation<Void> original) {
        original.call(dispatcher, state, camera, x, y, z, poseStack, SelfVisualsRenderer.collector(state, collector));
    }
}
