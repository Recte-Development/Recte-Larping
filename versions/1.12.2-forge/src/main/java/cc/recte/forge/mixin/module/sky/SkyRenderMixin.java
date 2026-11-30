package cc.recte.forge.mixin.module.sky;

import cc.recte.forge.sky.SkyPass;
import net.minecraft.client.renderer.RenderGlobal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The Sky module's sky in place of vanilla's, and clouds hidden where the selected sky hides them. */
@Mixin(RenderGlobal.class)
public abstract class SkyRenderMixin {
    @Inject(method = "renderSky(FI)V", at = @At("HEAD"), cancellable = true)
    private void recte$sky$replaceSky(float partialTicks, int pass, CallbackInfo ci) {
        if (SkyPass.draw(partialTicks)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderClouds", at = @At("HEAD"), cancellable = true)
    private void recte$sky$hideClouds(CallbackInfo ci) {
        if (SkyPass.hidesClouds()) {
            ci.cancel();
        }
    }
}
