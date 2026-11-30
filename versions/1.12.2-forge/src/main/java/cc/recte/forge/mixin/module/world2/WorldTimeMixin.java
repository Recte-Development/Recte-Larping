package cc.recte.forge.mixin.module.world2;

import cc.recte.module.impl.TimeChanger;
import cc.recte.module.impl.world.EnabledModules;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Shows TimeChanger's time in the client world. The sun, moon, stars, sky and fog colors and daylight all follow the
 * celestial angle; the world's stored clock keeps ticking with the server's.
 */
@Mixin(World.class)
public abstract class WorldTimeMixin {
    @ModifyArg(method = "getCelestialAngle", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/WorldProvider;calculateCelestialAngle(JF)F"), index = 0)
    private long recte$world2$localTime(long worldTime) {
        if (!((Object) this instanceof WorldClient)) {
            return worldTime;
        }
        TimeChanger changer = EnabledModules.get(TimeChanger.class);
        return changer == null ? worldTime : changer.dayTime(worldTime);
    }
}
