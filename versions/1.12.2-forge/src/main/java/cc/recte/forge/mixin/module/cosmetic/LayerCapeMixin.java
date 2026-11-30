package cc.recte.forge.mixin.module.cosmetic;

import cc.recte.forge.cosmetic.CosmeticWingsLayer;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.layers.LayerCape;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Vanilla hides the cape under an elytra; while wings replace the elytra, the cape shows as it would without one. */
@Mixin(LayerCape.class)
public abstract class LayerCapeMixin {
    @Redirect(method = "doRenderLayer(Lnet/minecraft/client/entity/AbstractClientPlayer;FFFFFFF)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/entity/AbstractClientPlayer;getItemStackFromSlot(Lnet/minecraft/inventory/EntityEquipmentSlot;)Lnet/minecraft/item/ItemStack;"))
    private ItemStack recte$cosmetics$chestWithoutReplacedElytra(AbstractClientPlayer player, EntityEquipmentSlot slot) {
        return CosmeticWingsLayer.replacesElytra(player) ? ItemStack.EMPTY : player.getItemStackFromSlot(slot);
    }
}
