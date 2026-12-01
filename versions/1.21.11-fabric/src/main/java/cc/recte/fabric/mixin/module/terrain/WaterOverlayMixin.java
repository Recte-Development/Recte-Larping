package cc.recte.fabric.mixin.module.terrain;

import cc.recte.fabric.terrain.TerrainRenderer;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The Underwater grade of Realistic Water takes the place of the water overlay on screen. */
@Mixin(ScreenEffectRenderer.class)
public abstract class WaterOverlayMixin {
    @Inject(method = "renderWater", at = @At("HEAD"), cancellable = true)
    private static void recte$terrain$hideOverlay(CallbackInfo ci) {
        if (TerrainRenderer.drawsUnderwater()) {
            ci.cancel();
        }
    }
}
