package cc.recte.fabric.mixin.module.world2;

import cc.recte.module.impl.NoWeather;
import cc.recte.module.impl.world.EnabledModules;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** NoWeather: no rain or snow is drawn. */
@Mixin(WeatherEffectRenderer.class)
public abstract class WeatherRenderMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void recte$world2$hideWeather(CallbackInfo ci) {
        if (EnabledModules.get(NoWeather.class) != null) {
            ci.cancel();
        }
    }
}
