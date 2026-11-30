package cc.recte.fabric.mixin.module.world2;

import cc.recte.module.impl.ParticleRemover;
import cc.recte.module.impl.world.EnabledModules;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.TerrainParticle;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Particle Remover. A hidden particle is still made, since callers such as fireworks set up the particle they get
 * back, but never added. Block breaking and hitting particles are added without a type, so they are told by class.
 */
@Mixin(ParticleEngine.class)
public abstract class ParticleRemoverMixin {
    @WrapWithCondition(method = "createParticle", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/particle/ParticleEngine;add(Lnet/minecraft/client/particle/Particle;)V"))
    private boolean recte$world2$keepParticle(ParticleEngine engine, Particle particle,
                                              @Local(argsOnly = true) ParticleOptions options) {
        ParticleRemover remover = EnabledModules.get(ParticleRemover.class);
        if (remover == null) {
            return true;
        }
        Identifier type = BuiltInRegistries.PARTICLE_TYPE.getKey(options.getType());
        boolean vanilla = type != null && type.getNamespace().equals(Identifier.DEFAULT_NAMESPACE);
        return !remover.hides(vanilla ? type.getPath() : null);
    }

    @Inject(method = "add", at = @At("HEAD"), cancellable = true)
    private void recte$world2$dropTerrain(Particle particle, CallbackInfo ci) {
        if (particle instanceof TerrainParticle) {
            ParticleRemover remover = EnabledModules.get(ParticleRemover.class);
            if (remover != null && remover.hidesTerrain()) {
                ci.cancel();
            }
        }
    }
}
