package cc.recte.fabric.mixin.module.cosmetic;

import cc.recte.Recte;
import cc.recte.fabric.cosmetic.FabricKnifeGame;
import cc.recte.module.impl.SwordSkins;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Below the default priority, so this applies first and its callback runs before the swing speed changes of
 * SwingAnimation and ViewModel at the same return.
 */
@Mixin(value = LivingEntity.class, priority = 900)
public abstract class KnifeSwingMixin {
    /** A drawn sword skin's attack clip follows vanilla's swing, so its duration is returned as vanilla's. */
    @Inject(method = "getCurrentSwingDuration", at = @At("RETURN"), cancellable = true)
    private void recte$cosmetics$keepVanillaSwing(CallbackInfoReturnable<Integer> cir) {
        LocalPlayer player = Minecraft.getInstance().player;
        if ((Object) this != player) {
            return;
        }
        InteractionHand hand = player.swinging && player.swingingArm != null ? player.swingingArm
                : InteractionHand.MAIN_HAND;
        SwordSkins skins = Recte.modules().get(SwordSkins.class);
        if (skins.keepsVanillaSwing(FabricKnifeGame.describe(player.getItemInHand(hand)))) {
            // Returning here skips the callbacks that would change the duration.
            cir.setReturnValue(cir.getReturnValue());
        }
    }
}
