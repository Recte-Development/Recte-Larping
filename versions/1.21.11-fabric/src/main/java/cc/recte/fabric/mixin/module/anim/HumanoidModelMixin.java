package cc.recte.fabric.mixin.module.anim;

import cc.recte.fabric.anim.AvatarAnimation;
import cc.recte.fabric.anim.RiggedModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Poses every humanoid model drawn for the local player: its skin, its armor and its cape. */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("HEAD"))
    private void recte$anim$straighten(HumanoidRenderState state, CallbackInfo ci) {
        if ((Object) this instanceof RiggedModel rigged) {
            rigged.recte$anim$straighten();
        }
    }

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
    private void recte$anim$animate(HumanoidRenderState state, CallbackInfo ci) {
        AvatarAnimation.pose((HumanoidModel<?>) (Object) this, state);
    }
}
