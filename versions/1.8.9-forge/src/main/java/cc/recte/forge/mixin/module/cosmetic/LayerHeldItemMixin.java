package cc.recte.forge.mixin.module.cosmetic;

import cc.recte.forge.cosmetic.CharacterView;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.renderer.entity.layers.LayerHeldItem;
import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The held item goes to the hand of the character that Player Model shows in place of your body. */
@Mixin(LayerHeldItem.class)
public abstract class LayerHeldItemMixin {
    @Unique
    private EntityLivingBase recte$cosmetics$holder;

    @Inject(method = "doRenderLayer", at = @At("HEAD"))
    private void recte$cosmetics$rememberHolder(EntityLivingBase entity, float limbSwing, float limbSwingAmount,
            float partialTicks, float ageInTicks, float netHeadYaw, float headPitch, float scale, CallbackInfo ci) {
        recte$cosmetics$holder = entity;
    }

    @Redirect(method = "doRenderLayer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/model/ModelBiped;postRenderArm(F)V"))
    private void recte$cosmetics$toCharacterHand(ModelBiped model, float scale) {
        if (CharacterView.replaces(recte$cosmetics$holder)) {
            CharacterView.toRightHand();
        } else {
            model.postRenderArm(scale);
        }
    }
}
