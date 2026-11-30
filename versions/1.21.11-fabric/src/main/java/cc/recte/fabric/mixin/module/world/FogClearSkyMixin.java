package cc.recte.fabric.mixin.module.world;

import cc.recte.module.impl.Fog;
import cc.recte.module.impl.world.EnabledModules;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment;
import net.minecraft.world.level.dimension.DimensionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Clear Sky: keeps vanilla's sky fog from climbing up the sky dome. Terrain fog and boss fog stay as they are. */
@Mixin(AtmosphericFogEnvironment.class)
public abstract class FogClearSkyMixin {
    @Inject(method = "setupFog", at = @At("RETURN"))
    private void recte$world$clearSky(FogData fogData, Camera camera, ClientLevel level, float renderDistance,
                                      DeltaTracker deltaTracker, CallbackInfo ci) {
        Fog fog = EnabledModules.get(Fog.class);
        if (fog != null && fog.clearsSky()
                && fog.appliesTo(level.dimensionType().skybox() == DimensionType.Skybox.OVERWORLD)
                && !Minecraft.getInstance().gui.getBossOverlay().shouldCreateWorldFog()) {
            fogData.skyEnd = Math.max(fogData.skyEnd, Fog.CLEAR_SKY_END);
        }
    }
}
