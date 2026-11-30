package cc.recte.forge.mixin.module.cosmetic;

import cc.recte.forge.cosmetic.SelectedCape;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayer.class)
public abstract class CapeLocationMixin {
    @Inject(method = "getLocationCape", at = @At("RETURN"), cancellable = true)
    private void recte$wearSelectedCape(CallbackInfoReturnable<ResourceLocation> cir) {
        ResourceLocation cape = SelectedCape.texture((AbstractClientPlayer) (Object) this);
        if (cape != null) {
            cir.setReturnValue(cape);
        }
    }

    /** Without an elytra texture, the elytra layer falls back to the cape. */
    @Inject(method = "getLocationElytra", at = @At("RETURN"), cancellable = true)
    private void recte$elytraShowsSelectedCape(CallbackInfoReturnable<ResourceLocation> cir) {
        if (SelectedCape.texture((AbstractClientPlayer) (Object) this) != null) {
            cir.setReturnValue(null);
        }
    }
}
