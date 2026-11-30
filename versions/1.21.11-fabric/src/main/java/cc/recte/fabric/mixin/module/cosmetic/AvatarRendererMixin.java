package cc.recte.fabric.mixin.module.cosmetic;

import cc.recte.fabric.cosmetic.CosmeticWingsLayer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void recte$addCosmeticLayers(EntityRendererProvider.Context context, boolean slim, CallbackInfo ci) {
        AvatarRenderer<?> renderer = (AvatarRenderer<?>) (Object) this;
        ((LivingEntityRendererAccessor) renderer).recte$addLayer(new CosmeticWingsLayer(renderer));
    }
}
