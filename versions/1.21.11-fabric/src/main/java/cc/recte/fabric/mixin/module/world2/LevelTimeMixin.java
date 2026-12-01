package cc.recte.fabric.mixin.module.world2;

import cc.recte.module.impl.TimeChanger;
import cc.recte.module.impl.world.EnabledModules;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Shows TimeChanger's time in the client world, whose sky and daylight follow its day time. The client's clock
 * ticks on from the stored value, which stays the server's.
 */
@Mixin(Level.class)
public abstract class LevelTimeMixin {
    @ModifyReturnValue(method = "getDayTime", at = @At("RETURN"))
    private long recte$world2$localTime(long dayTime) {
        if (!((Object) this instanceof ClientLevel)) {
            return dayTime;
        }
        TimeChanger changer = EnabledModules.get(TimeChanger.class);
        return changer == null ? dayTime : changer.dayTime(dayTime);
    }
}
