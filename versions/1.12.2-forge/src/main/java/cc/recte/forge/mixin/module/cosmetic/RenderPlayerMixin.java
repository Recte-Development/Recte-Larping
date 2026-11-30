package cc.recte.forge.mixin.module.cosmetic;

import cc.recte.forge.cosmetic.CosmeticHatsLayer;
import cc.recte.forge.cosmetic.CosmeticWingsLayer;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RenderPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderPlayer.class)
public abstract class RenderPlayerMixin {
    @Inject(method = "<init>(Lnet/minecraft/client/renderer/entity/RenderManager;Z)V", at = @At("RETURN"))
    private void recte$addCosmeticLayers(RenderManager renderManager, boolean smallArms, CallbackInfo ci) {
        RenderPlayer renderer = (RenderPlayer) (Object) this;
        renderer.addLayer(new CosmeticWingsLayer(renderer));
        renderer.addLayer(new CosmeticHatsLayer(renderer));
    }
}
