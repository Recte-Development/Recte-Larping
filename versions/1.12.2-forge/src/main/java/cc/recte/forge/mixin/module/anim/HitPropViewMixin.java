package cc.recte.forge.mixin.module.anim;

import cc.recte.forge.anim.PropHands;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumHandSide;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Yart's prop in first person: while a hit holds it up it replaces the main hand, item and arm; around that, the
 * hand's item sinks out of the way. Redirecting the call keeps other hooks inside the hand's method paired.
 */
@Mixin(ItemRenderer.class)
public abstract class HitPropViewMixin {
    @Redirect(method = "renderItemInFirstPerson(F)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemRenderer;renderItemInFirstPerson(Lnet/minecraft/client/entity/AbstractClientPlayer;FFLnet/minecraft/util/EnumHand;FLnet/minecraft/item/ItemStack;F)V",
            ordinal = 0))
    private void recte$anim$showHitProp(ItemRenderer renderer, AbstractClientPlayer player, float partialTicks,
                                        float pitch, EnumHand hand, float swingProgress, ItemStack stack,
                                        float equipProgress) {
        if (PropHands.renderInView(player.getPrimaryHand() == EnumHandSide.RIGHT, partialTicks)) {
            return;
        }
        float[] sink = PropHands.loweredItem(partialTicks);
        if (sink == null) {
            renderer.renderItemInFirstPerson(player, partialTicks, pitch, hand, swingProgress, stack, equipProgress);
            return;
        }
        GlStateManager.pushMatrix();
        GlStateManager.translate(0f, sink[0], sink[1]);
        renderer.renderItemInFirstPerson(player, partialTicks, pitch, hand, swingProgress, stack, equipProgress);
        GlStateManager.popMatrix();
    }
}
