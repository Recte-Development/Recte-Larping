package cc.recte.fabric.mixin.module.anim;

import cc.recte.fabric.anim.AvatarAnimation;
import cc.recte.fabric.anim.RiggedModel;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AvatarRenderer.class)
public abstract class EmoteAvatarRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
            at = @At("TAIL"))
    private void recte$anim$extractAnimation(Avatar avatar, AvatarRenderState state, float partialTick, CallbackInfo ci) {
        AvatarAnimation.extract(avatar, state, partialTick);
    }

    @Inject(method = "setupRotations(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;FF)V",
            at = @At("RETURN"))
    private void recte$anim$moveWholeBody(AvatarRenderState state, PoseStack poseStack, float bodyRot, float scale,
                                     CallbackInfo ci) {
        AvatarAnimation.moveWholeBody(state, poseStack);
    }

    /** The first-person arm is drawn from the shared model as it is, which the last third-person pose may have bent. */
    @Inject(method = "renderHand", at = @At("HEAD"))
    private void recte$anim$straightenArm(PoseStack poseStack, SubmitNodeCollector collector, int light, Identifier skin,
                                     ModelPart arm, boolean sleeve, CallbackInfo ci) {
        ((RiggedModel) ((AvatarRenderer<?>) (Object) this).getModel()).recte$anim$straighten();
    }
}
