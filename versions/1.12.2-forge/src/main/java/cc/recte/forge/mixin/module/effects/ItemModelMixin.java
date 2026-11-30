package cc.recte.forge.mixin.module.effects;

import cc.recte.forge.effects.HandTrails;
import net.minecraft.client.renderer.RenderItem;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderItem.class)
public abstract class ItemModelMixin {
    /** The item's transform is on the model-view stack here, ready for its model's quads. */
    @Inject(method = "renderModel(Lnet/minecraft/client/renderer/block/model/IBakedModel;ILnet/minecraft/item/ItemStack;)V",
            at = @At("HEAD"))
    private void recte$effects$captureBlade(IBakedModel model, int color, ItemStack stack, CallbackInfo ci) {
        HandTrails.capture(model, stack);
    }
}
