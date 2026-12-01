package cc.recte.fabric.mixin.module.terrain;

import cc.recte.fabric.terrain.TerrainRenderer;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Snow Ground's snowfall replaces the world's rain and snow while flakes are on screen. */
@Mixin(WeatherEffectRenderer.class)
public abstract class SnowfallWeatherMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void recte$terrain$hideWeather(CallbackInfo ci) {
        if (TerrainRenderer.hidesWeather()) {
            ci.cancel();
        }
    }
}
