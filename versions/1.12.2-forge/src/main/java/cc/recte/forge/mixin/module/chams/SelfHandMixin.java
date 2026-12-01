package cc.recte.forge.mixin.module.chams;

import cc.recte.forge.chams.SelfVisualsRenderer;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** SelfVisuals on the first-person hands: the arms, and the held items with Affect Held Items. */
@Mixin(ItemRenderer.class)
public abstract class SelfHandMixin {
    private static final String recte$chams$RENDER_HAND =
            "renderItemInFirstPerson(Lnet/minecraft/client/entity/AbstractClientPlayer;"
                    + "FFLnet/minecraft/util/EnumHand;FLnet/minecraft/item/ItemStack;F)V";
    private static final String recte$chams$RENDER_ITEM =
            "Lnet/minecraft/client/renderer/ItemRenderer;renderItemSide(Lnet/minecraft/entity/EntityLivingBase;"
                    + "Lnet/minecraft/item/ItemStack;"
                    + "Lnet/minecraft/client/renderer/block/model/ItemCameraTransforms$TransformType;Z)V";

    @Inject(method = "renderItemInFirstPerson(F)V", at = @At("HEAD"))
    private void recte$chams$beginSelfHands(float partialTicks, CallbackInfo ci) {
        SelfVisualsRenderer.beginHands();
    }

    @Inject(method = "renderItemInFirstPerson(F)V", at = @At("RETURN"))
    private void recte$chams$endSelfHands(float partialTicks, CallbackInfo ci) {
        SelfVisualsRenderer.endHands();
    }

    @Inject(method = recte$chams$RENDER_HAND, at = @At(value = "INVOKE", target = recte$chams$RENDER_ITEM))
    private void recte$chams$beginSelfItem(AbstractClientPlayer player, float partialTicks, float pitch,
                                           EnumHand hand, float swingProgress, ItemStack stack, float equipProgress,
                                           CallbackInfo ci) {
        SelfVisualsRenderer.beginHandItem();
    }

    @Inject(method = recte$chams$RENDER_HAND, at = @At(value = "INVOKE", target = recte$chams$RENDER_ITEM,
            shift = At.Shift.AFTER))
    private void recte$chams$endSelfItem(AbstractClientPlayer player, float partialTicks, float pitch,
                                         EnumHand hand, float swingProgress, ItemStack stack, float equipProgress,
                                         CallbackInfo ci) {
        SelfVisualsRenderer.endHandItem();
    }
}
