package cc.recte.forge.mixin.module.effects;

import cc.recte.module.impl.HitFx;
import net.minecraft.client.particle.EntityFX;
import net.minecraft.client.particle.EffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** HitFX replaces vanilla's hit particles; like the reference, it drops smoke too while it is on. */
@Mixin(EffectRenderer.class)
public abstract class VanillaHitParticlesMixin {
    /** Particle ids: crit, magic crit, smoke and large smoke. */
    private static final int[] recte$effects$HIT_PARTICLES = {9, 10, 11, 12};

    @Inject(method = "spawnEffectParticle", at = @At("HEAD"), cancellable = true)
    private void recte$effects$dropHitParticles(int id, double x, double y, double z, double vx, double vy, double vz,
                                                int[] parameters, CallbackInfoReturnable<EntityFX> cir) {
        for (int hitParticle : recte$effects$HIT_PARTICLES) {
            if (id == hitParticle && HitFx.replacesVanillaParticles()) {
                cir.setReturnValue(null);
                return;
            }
        }
    }
}
