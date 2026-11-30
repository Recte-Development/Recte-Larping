package cc.recte.forge.mixin.module.cosmetic;

import cc.recte.forge.cosmetic.CapeDownloads;
import cc.recte.forge.cosmetic.SkinUploads;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayer.class)
public abstract class CapeLocationMixin {
    @Inject(method = "getLocationCape", at = @At("RETURN"), cancellable = true)
    private void recte$cosmetics$wearSelectedCape(CallbackInfoReturnable<ResourceLocation> cir) {
        ResourceLocation cape = CapeDownloads.capeFor((AbstractClientPlayer) (Object) this);
        if (cape != null) {
            cir.setReturnValue(cape);
        }
    }

    /** Without an elytra texture, the elytra layer falls back to the cape. */
    @Inject(method = "getLocationElytra", at = @At("RETURN"), cancellable = true)
    private void recte$cosmetics$elytraShowsSelectedCape(CallbackInfoReturnable<ResourceLocation> cir) {
        if (CapeDownloads.capeFor((AbstractClientPlayer) (Object) this) != null) {
            cir.setReturnValue(null);
        }
    }

    @Inject(method = "getLocationSkin()Lnet/minecraft/util/ResourceLocation;", at = @At("RETURN"), cancellable = true)
    private void recte$cosmetics$wearChosenSkin(CallbackInfoReturnable<ResourceLocation> cir) {
        ResourceLocation skin = SkinUploads.skinFor((AbstractClientPlayer) (Object) this, cir.getReturnValue());
        if (skin != cir.getReturnValue()) {
            cir.setReturnValue(skin);
        }
    }

    @Inject(method = "getSkinType", at = @At("RETURN"), cancellable = true)
    private void recte$cosmetics$matchChosenArms(CallbackInfoReturnable<String> cir) {
        String type = SkinUploads.skinTypeFor((AbstractClientPlayer) (Object) this, cir.getReturnValue());
        if (!type.equals(cir.getReturnValue())) {
            cir.setReturnValue(type);
        }
    }
}
