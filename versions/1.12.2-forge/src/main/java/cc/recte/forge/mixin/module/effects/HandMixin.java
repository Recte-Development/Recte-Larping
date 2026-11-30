package cc.recte.forge.mixin.module.effects;

import cc.recte.forge.effects.HandTrails;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemRenderer.class)
public abstract class HandMixin {
    @Inject(method = "renderItemInFirstPerson(F)V", at = @At("HEAD"))
    private void recte$effects$beginHands(float partialTicks, CallbackInfo ci) {
        HandTrails.begin(partialTicks);
    }

    @Inject(method = "renderItemInFirstPerson(F)V", at = @At("RETURN"))
    private void recte$effects$drawHandTrails(float partialTicks, CallbackInfo ci) {
        HandTrails.end();
    }

    @Inject(method = "renderItemInFirstPerson(Lnet/minecraft/client/entity/AbstractClientPlayer;FFLnet/minecraft/util/EnumHand;FLnet/minecraft/item/ItemStack;F)V",
            at = @At("HEAD"))
    private void recte$effects$beginHand(AbstractClientPlayer player, float partialTicks, float pitch, EnumHand hand,
                                 float swingProgress, ItemStack stack, float equipProgress, CallbackInfo ci) {
        HandTrails.beginHand(hand, swingProgress);
    }

    @Inject(method = "renderItemInFirstPerson(Lnet/minecraft/client/entity/AbstractClientPlayer;FFLnet/minecraft/util/EnumHand;FLnet/minecraft/item/ItemStack;F)V",
            at = @At("RETURN"))
    private void recte$effects$endHand(AbstractClientPlayer player, float partialTicks, float pitch, EnumHand hand,
                               float swingProgress, ItemStack stack, float equipProgress, CallbackInfo ci) {
        HandTrails.endHand();
    }
}
