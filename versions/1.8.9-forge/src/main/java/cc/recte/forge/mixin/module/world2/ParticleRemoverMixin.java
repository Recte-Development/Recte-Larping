package cc.recte.forge.mixin.module.world2;

import cc.recte.module.impl.ParticleRemover;
import cc.recte.module.impl.world.EnabledModules;
import net.minecraft.client.particle.EffectRenderer;
import net.minecraft.client.particle.EntityDiggingFX;
import net.minecraft.client.particle.EntityFX;
import net.minecraft.client.particle.EntityFirework;
import net.minecraft.util.EnumParticleTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Particle Remover. Particles spawned by type are dropped before they are made, which their callers expect from a
 * spawn too far away. Block breaking and firework sparks and flashes are made without a type and added directly,
 * so those are told apart by class; a firework's starter stays, so its sounds still play.
 */
@Mixin(EffectRenderer.class)
public abstract class ParticleRemoverMixin {
    @Inject(method = "spawnEffectParticle", at = @At("HEAD"), cancellable = true)
    private void recte$world2$dropHidden(int particleId, double x, double y, double z, double xSpeed, double ySpeed,
                                         double zSpeed, int[] parameters, CallbackInfoReturnable<EntityFX> cir) {
        ParticleRemover remover = EnabledModules.get(ParticleRemover.class);
        if (remover == null) {
            return;
        }
        EnumParticleTypes type = EnumParticleTypes.getParticleFromId(particleId);
        if (remover.hides(type == null ? null : ParticleRemover.modernName(type.getParticleName()))) {
            cir.setReturnValue(null);
        }
    }

    @Inject(method = "addEffect", at = @At("HEAD"), cancellable = true)
    private void recte$world2$dropHiddenEffect(EntityFX effect, CallbackInfo ci) {
        ParticleRemover remover = EnabledModules.get(ParticleRemover.class);
        if (remover == null) {
            return;
        }
        boolean hidden = effect instanceof EntityDiggingFX ? remover.hidesTerrain()
                : effect instanceof EntityFirework.SparkFX ? remover.hides("firework")
                : effect instanceof EntityFirework.OverlayFX && remover.hides("flash");
        if (hidden) {
            ci.cancel();
        }
    }
}
