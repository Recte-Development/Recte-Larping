package cc.recte.forge.mixin.module.world2;

import cc.recte.module.impl.NoWeather;
import cc.recte.module.impl.world.EnabledModules;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** NoWeather: the client world reports no rain or thunder, so its sky, fog, light and rain particles stay clear. */
@Mixin(World.class)
public abstract class WorldWeatherMixin {
    @Inject(method = {"getRainStrength", "getThunderStrength"}, at = @At("HEAD"), cancellable = true)
    private void recte$world2$clearWeather(float partialTicks, CallbackInfoReturnable<Float> cir) {
        if ((Object) this instanceof WorldClient && EnabledModules.get(NoWeather.class) != null) {
            cir.setReturnValue(0f);
        }
    }
}
