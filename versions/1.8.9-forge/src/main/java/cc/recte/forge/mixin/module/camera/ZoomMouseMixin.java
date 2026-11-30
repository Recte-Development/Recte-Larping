package cc.recte.forge.mixin.module.camera;

import cc.recte.module.impl.Zoom;
import net.minecraft.client.renderer.EntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Zoom's Reduce Sensitivity: scales the mouse turn, with and without the cinematic camera. */
@Mixin(EntityRenderer.class)
public abstract class ZoomMouseMixin {
    @ModifyArg(method = "updateCameraAndRender",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/entity/EntityPlayerSP;setAngles(FF)V"),
            index = 0)
    private float recte$camera$zoomYaw(float yaw) {
        return (float) (yaw * Zoom.sensitivity());
    }

    @ModifyArg(method = "updateCameraAndRender",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/entity/EntityPlayerSP;setAngles(FF)V"),
            index = 1)
    private float recte$camera$zoomPitch(float pitch) {
        return (float) (pitch * Zoom.sensitivity());
    }
}
