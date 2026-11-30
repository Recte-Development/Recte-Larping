package cc.recte.forge.mixin.module.chams;

import cc.recte.forge.chams.SelfVisualsRenderer;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.entity.layers.LayerHeldItem;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** SelfVisuals copies of the local player's held items, after vanilla draws them. */
@Mixin(LayerHeldItem.class)
public abstract class SelfHeldItemMixin {
    @Redirect(method = "renderHeldItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemRenderer;renderItemSide(Lnet/minecraft/entity/EntityLivingBase;"
                    + "Lnet/minecraft/item/ItemStack;"
                    + "Lnet/minecraft/client/renderer/block/model/ItemCameraTransforms$TransformType;Z)V"))
    private void recte$chams$drawHeldItem(ItemRenderer renderer, EntityLivingBase entity, ItemStack stack,
                                          ItemCameraTransforms.TransformType transform, boolean leftHanded) {
        SelfVisualsRenderer.drawHeldItem(renderer, entity, stack, transform, leftHanded);
    }
}
