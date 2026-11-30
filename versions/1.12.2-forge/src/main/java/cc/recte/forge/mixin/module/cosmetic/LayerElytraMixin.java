package cc.recte.forge.mixin.module.cosmetic;

import cc.recte.forge.cosmetic.CosmeticWingsLayer;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.layers.LayerElytra;
import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Skips a worn elytra while the Wings module's wings replace it. */
@Mixin(LayerElytra.class)
public abstract class LayerElytraMixin {
    @Inject(method = "doRenderLayer(Lnet/minecraft/entity/EntityLivingBase;FFFFFFF)V", at = @At("HEAD"),
            cancellable = true)
    private void recte$cosmetics$skipReplacedElytra(EntityLivingBase entity, float limbSwing, float limbSwingAmount,
                                          float partialTicks, float ageInTicks, float netHeadYaw, float headPitch,
                                          float scale, CallbackInfo ci) {
        if (entity instanceof AbstractClientPlayer && CosmeticWingsLayer.replacesElytra((AbstractClientPlayer) entity)) {
            ci.cancel();
        }
    }
}
