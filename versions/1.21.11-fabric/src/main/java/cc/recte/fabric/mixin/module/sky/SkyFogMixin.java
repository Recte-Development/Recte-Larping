package cc.recte.fabric.mixin.module.sky;

import cc.recte.fabric.sky.SkyPass;
import cc.recte.module.impl.Sky;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Atmospheric fog under the Sky module: world styles scale its distances by Fog Distance, and the fog takes the
 * sky's horizon color (world styles with Match Fog, shader styles always). Priority 900 runs the scaling before
 * the Fog module's Clear Sky raises the sky end, the reference's order.
 */
@Mixin(value = AtmosphericFogEnvironment.class, priority = 900)
public abstract class SkyFogMixin {
    @Inject(method = "setupFog", at = @At("RETURN"))
    private void recte$sky$scaleFog(FogData fogData, Camera camera, ClientLevel level, float renderDistance,
                                    DeltaTracker deltaTracker, CallbackInfo ci) {
        Sky sky = SkyPass.activeWorld();
        if (sky == null) {
            return;
        }
        float scale = sky.fogDistance();
        fogData.environmentalStart *= scale;
        fogData.environmentalEnd *= scale;
        fogData.skyEnd *= scale;
        fogData.cloudEnd *= scale;
    }

    @Inject(method = "getBaseColor", at = @At("RETURN"), cancellable = true)
    private void recte$sky$matchFog(ClientLevel level, Camera camera, int renderDistance, float partialTick,
                                    CallbackInfoReturnable<Integer> cir) {
        Sky sky = SkyPass.active();
        if (sky != null && sky.tintsFog()) {
            cir.setReturnValue(sky.fogColor());
        }
    }
}
