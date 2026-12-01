package cc.recte.forge.mixin.module.cosmetic;

import cc.recte.Recte;
import cc.recte.forge.cosmetic.ForgeKnifeGame;
import cc.recte.module.impl.SwordSkins;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.EnumHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Below the default priority, so this applies first and its callback runs before the swing speed changes of
 * SwingAnimation and ViewModel at the same return.
 */
@Mixin(value = EntityLivingBase.class, priority = 900)
public abstract class KnifeSwingMixin {
    /** A drawn sword skin's attack clip follows vanilla's swing, so its duration is returned as vanilla's. */
    @Inject(method = "getArmSwingAnimationEnd", at = @At("RETURN"), cancellable = true)
    private void recte$cosmetics$keepVanillaSwing(CallbackInfoReturnable<Integer> cir) {
        EntityPlayerSP player = Minecraft.getMinecraft().player;
        if ((Object) this != player) {
            return;
        }
        EnumHand hand = player.isSwingInProgress && player.swingingHand != null ? player.swingingHand
                : EnumHand.MAIN_HAND;
        SwordSkins skins = Recte.modules().get(SwordSkins.class);
        if (skins.keepsVanillaSwing(ForgeKnifeGame.describe(player.getHeldItem(hand)))) {
            // Returning here skips the callbacks that would change the duration.
            cir.setReturnValue(cir.getReturnValue());
        }
    }
}
