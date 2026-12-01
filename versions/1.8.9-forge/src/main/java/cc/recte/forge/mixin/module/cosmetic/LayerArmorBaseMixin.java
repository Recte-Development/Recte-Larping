package cc.recte.forge.mixin.module.cosmetic;

import cc.recte.forge.cosmetic.CharacterView;
import cc.recte.forge.cosmetic.CosmeticKorbloxLayer;
import cc.recte.module.impl.HeadlessKorblox;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.layers.LayerArmorBase;
import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** With Hide Helmets, no helmet draws on a hidden head; no armor draws on a body a character replaces. */
@Mixin(LayerArmorBase.class)
public abstract class LayerArmorBaseMixin {
    @Inject(method = "renderLayer(Lnet/minecraft/entity/EntityLivingBase;FFFFFFFI)V", at = @At("HEAD"),
            cancellable = true)
    private void recte$cosmetics$skipHiddenHelmet(EntityLivingBase entity, float limbSwing, float limbSwingAmount,
                                        float partialTicks, float ageInTicks, float netHeadYaw, float headPitch,
                                        float scale, int armorSlot, CallbackInfo ci) {
        // Slot 4 is the helmet.
        if (CharacterView.replaces(entity) || armorSlot == 4 && entity instanceof AbstractClientPlayer
                && CosmeticKorbloxLayer.headLevel((AbstractClientPlayer) entity) == HeadlessKorblox.HEAD_AND_HELMET_HIDDEN) {
            ci.cancel();
        }
    }
}
