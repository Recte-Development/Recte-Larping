package cc.recte.fabric.mixin.module.guiworld;

import cc.recte.fabric.guiworld.FabricWorldView;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.LevelRenderer;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 3D Click UI: the panel is projected with the matrices the world is drawn with. */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void recte$guiworld$captureCamera(GraphicsResourceAllocator allocator, DeltaTracker deltaTracker,
                                              boolean renderOutline, Camera camera, Matrix4f view,
                                              Matrix4f projection, Matrix4f cullingProjection, GpuBufferSlice fog,
                                              Vector4f fogColor, boolean worldFog, CallbackInfo ci) {
        FabricWorldView.capture(camera, view, projection);
    }
}
