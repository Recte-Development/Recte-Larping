package cc.recte.forge.mixin.module.player;

import cc.recte.forge.player.FirstPersonItem;
import net.minecraft.client.renderer.RenderItem;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderItem.class)
public abstract class RenderItemMixin {
    @Inject(method = "renderItem(Lnet/minecraft/item/ItemStack;"
            + "Lnet/minecraft/client/renderer/block/model/IBakedModel;)V", at = @At("HEAD"))
    private void recte$player$trackFirstPersonItem(ItemStack stack, IBakedModel model, CallbackInfo ci) {
        FirstPersonItem.track(model);
    }
}
