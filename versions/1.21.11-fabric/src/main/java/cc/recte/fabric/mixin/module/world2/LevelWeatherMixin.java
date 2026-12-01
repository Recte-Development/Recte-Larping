package cc.recte.fabric.mixin.module.world2;

import cc.recte.module.impl.NoWeather;
import cc.recte.module.impl.world.EnabledModules;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** NoWeather: the client world reports no rain or thunder, so its sky, fog, light and rain particles stay clear. */
@Mixin(Level.class)
public abstract class LevelWeatherMixin {
    @Inject(method = {"getRainLevel", "getThunderLevel"}, at = @At("HEAD"), cancellable = true)
    private void recte$world2$clearWeather(float partialTick, CallbackInfoReturnable<Float> cir) {
        if ((Object) this instanceof ClientLevel && EnabledModules.get(NoWeather.class) != null) {
            cir.setReturnValue(0f);
        }
    }
}
