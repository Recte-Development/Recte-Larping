package cc.recte.fabric.mixin.module.chams;

import cc.recte.fabric.chams.CrystalViewRenderer;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Crystal View's Hide Vanilla Particles; callers of createParticle accept a null particle. */
@Mixin(ParticleEngine.class)
public abstract class CrystalParticleMixin {
    @Inject(method = "createParticle", at = @At("HEAD"), cancellable = true)
    private void recte$chams$hideBlast(ParticleOptions options, double x, double y, double z, double xSpeed,
                                       double ySpeed, double zSpeed, CallbackInfoReturnable<Particle> cir) {
        if (CrystalViewRenderer.hidesParticle(options, x, y, z)) {
            cir.setReturnValue(null);
        }
    }
}
