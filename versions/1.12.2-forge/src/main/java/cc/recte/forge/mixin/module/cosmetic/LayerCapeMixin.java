package cc.recte.forge.mixin.module.cosmetic;

import cc.recte.forge.cosmetic.CharacterView;
import cc.recte.forge.cosmetic.CosmeticWingsLayer;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.layers.LayerCape;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Vanilla hides the cape under an elytra; while wings replace the elytra, the cape shows as it would without one. */
@Mixin(LayerCape.class)
public abstract class LayerCapeMixin {
    @Redirect(method = "doRenderLayer(Lnet/minecraft/client/entity/AbstractClientPlayer;FFFFFFF)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/entity/AbstractClientPlayer;getItemStackFromSlot(Lnet/minecraft/inventory/EntityEquipmentSlot;)Lnet/minecraft/item/ItemStack;"))
    private ItemStack recte$cosmetics$chestWithoutReplacedElytra(AbstractClientPlayer player, EntityEquipmentSlot slot) {
        return CosmeticWingsLayer.replacesElytra(player) ? ItemStack.EMPTY : player.getItemStackFromSlot(slot);
    }

    /** A character in place of the body wears no cape. */
    @Inject(method = "doRenderLayer(Lnet/minecraft/client/entity/AbstractClientPlayer;FFFFFFF)V", at = @At("HEAD"),
            cancellable = true)
    private void recte$cosmetics$noCapeOnCharacter(AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
            float partialTicks, float ageInTicks, float netHeadYaw, float headPitch, float scale, CallbackInfo ci) {
        if (CharacterView.replaces(player)) {
            ci.cancel();
        }
    }
}
