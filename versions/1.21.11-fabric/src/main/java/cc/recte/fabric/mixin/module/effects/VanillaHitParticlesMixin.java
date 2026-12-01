package cc.recte.fabric.mixin.module.effects;

import cc.recte.module.impl.HitFx;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.ParticleTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** HitFX replaces vanilla's hit particles; like the reference, it drops every kind of smoke too while it is on. */
@Mixin(ParticleEngine.class)
public abstract class VanillaHitParticlesMixin {
    @Inject(method = "createParticle", at = @At("HEAD"), cancellable = true)
    private void recte$effects$dropHitParticles(ParticleOptions options, double x, double y, double z,
                                                double vx, double vy, double vz, CallbackInfoReturnable<Particle> cir) {
        ParticleType<?> type = options.getType();
        if ((type == ParticleTypes.SMOKE || type == ParticleTypes.LARGE_SMOKE || type == ParticleTypes.WHITE_SMOKE
                || type == ParticleTypes.CAMPFIRE_COSY_SMOKE || type == ParticleTypes.CAMPFIRE_SIGNAL_SMOKE
                || type == ParticleTypes.CRIT || type == ParticleTypes.ENCHANTED_HIT
                || type == ParticleTypes.DAMAGE_INDICATOR || type == ParticleTypes.SWEEP_ATTACK)
                && HitFx.replacesVanillaParticles()) {
            cir.setReturnValue(null);
        }
    }
}
