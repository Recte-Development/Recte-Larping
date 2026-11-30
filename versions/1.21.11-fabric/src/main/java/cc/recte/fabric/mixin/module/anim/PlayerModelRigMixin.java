package cc.recte.fabric.mixin.module.anim;

import cc.recte.fabric.anim.LimbRig;
import cc.recte.fabric.anim.RiggedModel;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
public abstract class PlayerModelRigMixin implements RiggedModel {
    /** Built on the first bend, so models nobody bends keep their vanilla parts only. */
    @Unique
    private LimbRig recte$anim$rig;

    @Override
    public void recte$anim$bend(float[] bends) {
        if (recte$anim$rig == null) {
            recte$anim$rig = new LimbRig((PlayerModel) (Object) this);
        }
        recte$anim$rig.bend(bends);
    }

    @Override
    public void recte$anim$straighten() {
        if (recte$anim$rig != null) {
            recte$anim$rig.straighten();
        }
    }

    @Override
    public void recte$anim$followForearm(HumanoidArm arm, PoseStack poseStack) {
        if (recte$anim$rig != null) {
            recte$anim$rig.followForearm(arm, poseStack);
        }
    }

    @Inject(method = "translateToHand(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;)V",
            at = @At("RETURN"))
    private void recte$anim$holdInBentHand(AvatarRenderState state, HumanoidArm arm, PoseStack poseStack,
                                      CallbackInfo ci) {
        recte$anim$followForearm(arm, poseStack);
    }
}
