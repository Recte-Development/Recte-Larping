package cc.recte.forge.mixin.module.effects;

import cc.recte.module.impl.HitFx;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** No vanilla crit sparks around your target while HitFX draws its own. */
@Mixin(EntityPlayerSP.class)
public abstract class CritMixin {
    @Inject(method = {"onCriticalHit", "onEnchantmentCritical"}, at = @At("HEAD"), cancellable = true)
    private void recte$effects$skipCritParticles(Entity target, CallbackInfo ci) {
        if (HitFx.replacesVanillaParticles()) {
            ci.cancel();
        }
    }
}
