package cc.recte.forge.mixin.module.chams;

import cc.recte.forge.chams.SelfVisualsRenderer;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.entity.layers.LayerHeldItem;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** SelfVisuals copies of the local player's held item, after vanilla draws it. */
@Mixin(LayerHeldItem.class)
public abstract class SelfHeldItemMixin {
    // The redirected call takes vanilla's TransformType, which Forge deprecates; 1.8.9 has no other type for it.
    @SuppressWarnings("deprecation")
    @Redirect(method = "doRenderLayer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemRenderer;renderItem(Lnet/minecraft/entity/EntityLivingBase;"
                    + "Lnet/minecraft/item/ItemStack;"
                    + "Lnet/minecraft/client/renderer/block/model/ItemCameraTransforms$TransformType;)V"))
    private void recte$chams$drawHeldItem(ItemRenderer renderer, EntityLivingBase entity, ItemStack stack,
                                          net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType transform) {
        SelfVisualsRenderer.drawHeldItem(renderer, entity, stack, transform);
    }
}
