package cc.recte.fabric.mixin.module.sky;

import cc.recte.fabric.sky.SkyPass;
import cc.recte.module.impl.Sky;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Starts the sky's frame and leaves out the clouds pass while a world style hides clouds. */
@Mixin(LevelRenderer.class)
public abstract class SkyLevelMixin {
    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void recte$sky$beginFrame(CallbackInfo ci) {
        SkyPass.beginFrame();
    }

    @Inject(method = "addCloudsPass", at = @At("HEAD"), cancellable = true)
    private void recte$sky$hideClouds(CallbackInfo ci) {
        Sky sky = SkyPass.activeWorld();
        if (sky != null && !sky.showsClouds()) {
            ci.cancel();
        }
    }
}
