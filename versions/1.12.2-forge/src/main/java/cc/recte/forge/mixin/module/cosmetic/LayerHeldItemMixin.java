package cc.recte.forge.mixin.module.cosmetic;

import cc.recte.forge.cosmetic.CharacterView;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.entity.layers.LayerHeldItem;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHandSide;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Held items go to the hands of the character that Player Model shows in place of your body. */
@Mixin(LayerHeldItem.class)
public abstract class LayerHeldItemMixin {
    @Unique
    private EntityLivingBase recte$cosmetics$holder;

    @Shadow
    protected abstract void translateToHand(EnumHandSide side);

    @Inject(method = "renderHeldItem", at = @At("HEAD"))
    private void recte$cosmetics$rememberHolder(EntityLivingBase entity, ItemStack stack,
            ItemCameraTransforms.TransformType transform, EnumHandSide side, CallbackInfo ci) {
        recte$cosmetics$holder = entity;
    }

    @Redirect(method = "renderHeldItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/layers/LayerHeldItem;translateToHand(Lnet/minecraft/util/EnumHandSide;)V"))
    private void recte$cosmetics$toCharacterHand(LayerHeldItem layer, EnumHandSide side) {
        if (CharacterView.replaces(recte$cosmetics$holder)) {
            CharacterView.toHand(side == EnumHandSide.RIGHT);
        } else {
            translateToHand(side);
        }
    }
}
