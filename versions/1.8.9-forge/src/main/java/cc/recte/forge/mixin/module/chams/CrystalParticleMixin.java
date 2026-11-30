package cc.recte.forge.mixin.module.chams;

import cc.recte.forge.chams.CrystalViewRenderer;
import net.minecraft.client.particle.EntityFX;
import net.minecraft.client.renderer.RenderGlobal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Crystal View's Hide Vanilla Particles; callers of spawnEntityFX accept a null particle. */
@Mixin(RenderGlobal.class)
public abstract class CrystalParticleMixin {
    @Inject(method = "spawnEntityFX", at = @At("HEAD"), cancellable = true)
    private void recte$chams$hideBlast(int particleId, boolean ignoreRange, double x, double y, double z,
                                       double xSpeed, double ySpeed, double zSpeed, int[] arguments,
                                       CallbackInfoReturnable<EntityFX> cir) {
        if (CrystalViewRenderer.hidesParticle(particleId, x, y, z)) {
            cir.setReturnValue(null);
        }
    }
}
