package cc.recte.fabric.mixin.module.effects;

import cc.recte.module.impl.HitFx;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** HitFX's Entity Hit Color: hurt models take the HitFX color as their tint. */
@Mixin(LivingEntityRenderer.class)
public abstract class HurtTintMixin {
    @Inject(method = "getModelTint", at = @At("RETURN"), cancellable = true)
    private void recte$effects$tintHurtModel(LivingEntityRenderState state, CallbackInfoReturnable<Integer> cir) {
        if (state.hasRedOverlay) {
            int tint = HitFx.hurtTint();
            if (tint != 0) {
                cir.setReturnValue(tint);
            }
        }
    }
}
