package cc.recte.forge.mixin.module.effects;

import cc.recte.module.impl.HitFx;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** HitFX replaces vanilla's hit particles; like the reference, it drops smoke too while it is on. */
@Mixin(ParticleManager.class)
public abstract class VanillaHitParticlesMixin {
    /** Particle ids: crit, magic crit, smoke, large smoke, damage indicator and sweep. */
    private static final int[] recte$effects$HIT_PARTICLES = {9, 10, 11, 12, 44, 45};

    @Inject(method = "spawnEffectParticle", at = @At("HEAD"), cancellable = true)
    private void recte$effects$dropHitParticles(int id, double x, double y, double z, double vx, double vy, double vz,
                                                int[] parameters, CallbackInfoReturnable<Particle> cir) {
        for (int hitParticle : recte$effects$HIT_PARTICLES) {
            if (id == hitParticle && HitFx.replacesVanillaParticles()) {
                cir.setReturnValue(null);
                return;
            }
        }
    }
}
