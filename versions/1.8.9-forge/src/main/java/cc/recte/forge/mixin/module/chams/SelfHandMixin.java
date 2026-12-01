package cc.recte.forge.mixin.module.chams;

import cc.recte.forge.chams.SelfVisualsRenderer;
import net.minecraft.client.renderer.ItemRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** SelfVisuals on the first-person hands: the arms, and the held item with Affect Held Items. */
@Mixin(ItemRenderer.class)
public abstract class SelfHandMixin {
    private static final String recte$chams$RENDER_ITEM =
            "Lnet/minecraft/client/renderer/ItemRenderer;renderItem(Lnet/minecraft/entity/EntityLivingBase;"
                    + "Lnet/minecraft/item/ItemStack;"
                    + "Lnet/minecraft/client/renderer/block/model/ItemCameraTransforms$TransformType;)V";

    @Inject(method = "renderItemInFirstPerson", at = @At("HEAD"))
    private void recte$chams$beginSelfHands(float partialTicks, CallbackInfo ci) {
        SelfVisualsRenderer.beginHands();
    }

    @Inject(method = "renderItemInFirstPerson", at = @At("RETURN"))
    private void recte$chams$endSelfHands(float partialTicks, CallbackInfo ci) {
        SelfVisualsRenderer.endHands();
    }

    @Inject(method = "renderItemInFirstPerson", at = @At(value = "INVOKE", target = recte$chams$RENDER_ITEM))
    private void recte$chams$beginSelfItem(float partialTicks, CallbackInfo ci) {
        SelfVisualsRenderer.beginHandItem();
    }

    @Inject(method = "renderItemInFirstPerson", at = @At(value = "INVOKE", target = recte$chams$RENDER_ITEM,
            shift = At.Shift.AFTER))
    private void recte$chams$endSelfItem(float partialTicks, CallbackInfo ci) {
        SelfVisualsRenderer.endHandItem();
    }
}
