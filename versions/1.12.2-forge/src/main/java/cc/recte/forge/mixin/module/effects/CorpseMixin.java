package cc.recte.forge.mixin.module.effects;

import cc.recte.module.impl.KillFx;
import cc.recte.module.impl.effect.Effects;
import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RenderManager.class)
public abstract class CorpseMixin {
    /** A KillFX finisher draws the victim's body itself while it plays. */
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private void recte$effects$hideFinisherCorpse(Entity entity, ICamera camera, double camX, double camY, double camZ,
                                          CallbackInfoReturnable<Boolean> cir) {
        KillFx killFx = Effects.find(KillFx.class);
        if (killFx != null && killFx.isEnabled() && killFx.hides(entity.getEntityId())) {
            cir.setReturnValue(false);
        }
    }
}
