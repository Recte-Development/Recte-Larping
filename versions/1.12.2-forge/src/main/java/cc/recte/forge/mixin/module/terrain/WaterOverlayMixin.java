package cc.recte.forge.mixin.module.terrain;

import cc.recte.forge.terrain.TerrainRenderer;
import net.minecraft.client.renderer.ItemRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The Underwater grade of Realistic Water takes the place of the water overlay on screen. */
@Mixin(ItemRenderer.class)
public abstract class WaterOverlayMixin {
    @Inject(method = "renderWaterOverlayTexture", at = @At("HEAD"), cancellable = true)
    private void recte$terrain$hideOverlay(float partialTicks, CallbackInfo ci) {
        if (TerrainRenderer.drawsUnderwater()) {
            ci.cancel();
        }
    }
}
