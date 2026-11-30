package cc.recte.forge.mixin.module.cosmetic;

import cc.recte.forge.cosmetic.CosmeticKorbloxLayer;
import cc.recte.module.impl.HeadlessKorblox;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.layers.LayerCustomHead;
import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** With Hide Helmets, no skull, pumpkin or block draws on a hidden head. */
@Mixin(LayerCustomHead.class)
public abstract class LayerCustomHeadMixin {
    @Inject(method = "doRenderLayer(Lnet/minecraft/entity/EntityLivingBase;FFFFFFF)V", at = @At("HEAD"),
            cancellable = true)
    private void recte$cosmetics$skipHiddenHead(EntityLivingBase entity, float limbSwing, float limbSwingAmount,
                                      float partialTicks, float ageInTicks, float netHeadYaw, float headPitch,
                                      float scale, CallbackInfo ci) {
        if (entity instanceof AbstractClientPlayer && CosmeticKorbloxLayer.headLevel((AbstractClientPlayer) entity)
                == HeadlessKorblox.HEAD_AND_HELMET_HIDDEN) {
            ci.cancel();
        }
    }
}
