package cc.recte.forge.mixin.module.cosmetic;

import cc.recte.forge.cosmetic.KnifeHandRenderer;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ItemRenderer.class)
public abstract class KnifeHandMixin {
    /**
     * A drawn sword skin replaces the whole hand, so vanilla's arm, item and swing, and the other hooks inside the
     * per-hand renderItemInFirstPerson, are skipped together for it.
     */
    @Redirect(method = "renderItemInFirstPerson(F)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemRenderer;renderItemInFirstPerson(Lnet/minecraft/client/entity/AbstractClientPlayer;"
                    + "FFLnet/minecraft/util/EnumHand;FLnet/minecraft/item/ItemStack;F)V"))
    private void recte$cosmetics$drawSwordSkin(ItemRenderer renderer, AbstractClientPlayer player, float partialTicks,
                                               float pitch, EnumHand hand, float swing, ItemStack stack, float equip) {
        if (!KnifeHandRenderer.render(player, hand, swing, stack, equip, partialTicks)) {
            renderer.renderItemInFirstPerson(player, partialTicks, pitch, hand, swing, stack, equip);
        }
    }
}
