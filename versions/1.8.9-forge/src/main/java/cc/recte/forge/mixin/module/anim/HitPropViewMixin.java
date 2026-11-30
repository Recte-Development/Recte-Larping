package cc.recte.forge.mixin.module.anim;

import cc.recte.forge.anim.PropHands;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.ItemRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Yart's prop in first person: while a hit holds it up it replaces vanilla's first-person pass, item and arm;
 * around that, the item sinks out of the way. Redirecting the call keeps other hooks inside that pass paired.
 */
@Mixin(EntityRenderer.class)
public abstract class HitPropViewMixin {
    @Redirect(method = "renderHand", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemRenderer;renderItemInFirstPerson(F)V"))
    private void recte$anim$showHitProp(ItemRenderer renderer, float partialTicks) {
        if (PropHands.renderInView(renderer, partialTicks)) {
            return;
        }
        float[] sink = PropHands.loweredItem(partialTicks);
        if (sink == null) {
            renderer.renderItemInFirstPerson(partialTicks);
            return;
        }
        GlStateManager.pushMatrix();
        GlStateManager.translate(0f, sink[0], sink[1]);
        renderer.renderItemInFirstPerson(partialTicks);
        GlStateManager.popMatrix();
    }
}
