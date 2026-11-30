package cc.recte.fabric.mixin.module.player;

import cc.recte.module.impl.player.FirstPersonHands;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    // Only the arm animation reads this; the swing packet goes out on every attack whatever it returns.
    @Inject(method = "getCurrentSwingDuration", at = @At("RETURN"), cancellable = true)
    private void recte$player$localSwingDuration(CallbackInfoReturnable<Integer> cir) {
        if ((Object) this != Minecraft.getInstance().player) {
            return;
        }
        int vanilla = cir.getReturnValue();
        int ticks = FirstPersonHands.swingDuration(vanilla);
        if (ticks != vanilla) {
            cir.setReturnValue(ticks);
        }
    }
}
