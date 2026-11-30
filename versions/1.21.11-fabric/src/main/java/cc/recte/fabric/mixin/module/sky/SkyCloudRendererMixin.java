package cc.recte.fabric.mixin.module.sky;

import cc.recte.fabric.sky.SkyPass;
import net.minecraft.client.renderer.CloudRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hides clouds once a shader style has drawn this frame. The clouds pass is scheduled before the frame runs, so
 * only the cloud renderer itself can see that the sky drew.
 */
@Mixin(CloudRenderer.class)
public abstract class SkyCloudRendererMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void recte$sky$hideClouds(CallbackInfo ci) {
        if (SkyPass.shaderDrawn()) {
            ci.cancel();
        }
    }
}
