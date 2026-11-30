package cc.recte.fabric.mixin.module.effects;

import cc.recte.module.impl.KillFx;
import cc.recte.module.impl.effect.Effects;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderDispatcher.class)
public abstract class CorpseMixin {
    /** A KillFX finisher draws the victim's body itself while it plays. */
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private <E extends Entity> void recte$effects$hideFinisherCorpse(E entity, Frustum frustum, double x, double y, double z,
                                                             CallbackInfoReturnable<Boolean> cir) {
        KillFx killFx = Effects.find(KillFx.class);
        if (killFx != null && killFx.isEnabled() && killFx.hides(entity.getId())) {
            cir.setReturnValue(false);
        }
    }
}
