package cc.recte.forge.mixin.module.player;

import cc.recte.module.impl.player.FirstPersonHands;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityLivingBase.class)
public abstract class EntityLivingBaseMixin {
    // Only the arm animation reads this; the swing packet goes out on every attack whatever it returns.
    @Inject(method = "getArmSwingAnimationEnd", at = @At("RETURN"), cancellable = true)
    private void recte$player$localSwingDuration(CallbackInfoReturnable<Integer> cir) {
        if ((Object) this != Minecraft.getMinecraft().thePlayer) {
            return;
        }
        int vanilla = cir.getReturnValue();
        int ticks = FirstPersonHands.swingDuration(vanilla);
        if (ticks != vanilla) {
            cir.setReturnValue(ticks);
        }
    }
}
