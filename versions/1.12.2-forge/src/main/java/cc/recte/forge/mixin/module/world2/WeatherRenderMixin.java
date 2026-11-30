package cc.recte.forge.mixin.module.world2;

import cc.recte.module.impl.NoWeather;
import cc.recte.module.impl.world.EnabledModules;
import net.minecraft.client.renderer.EntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** NoWeather: no rain or snow, including what a dimension's own Forge weather renderer would draw. */
@Mixin(EntityRenderer.class)
public abstract class WeatherRenderMixin {
    @Inject(method = "renderRainSnow", at = @At("HEAD"), cancellable = true)
    private void recte$world2$hideWeather(float partialTicks, CallbackInfo ci) {
        if (EnabledModules.get(NoWeather.class) != null) {
            ci.cancel();
        }
    }
}
