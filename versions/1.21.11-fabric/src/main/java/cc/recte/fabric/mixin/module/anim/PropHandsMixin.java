package cc.recte.fabric.mixin.module.anim;

import cc.recte.fabric.anim.PropHands;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Emote and Yart props take the local player's hands in place of the held items. */
@Mixin(ItemInHandLayer.class)
public abstract class PropHandsMixin {
    @Shadow
    protected abstract void submitArmWithItem(ArmedEntityRenderState state, ItemStackRenderState item, ItemStack stack,
                                              HumanoidArm arm, PoseStack poseStack, SubmitNodeCollector collector,
                                              int light);

    @Inject(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;"
            + "ILnet/minecraft/client/renderer/entity/state/ArmedEntityRenderState;FF)V", at = @At("HEAD"),
            cancellable = true)
    private void recte$anim$submitProps(PoseStack poseStack, SubmitNodeCollector collector, int light,
                                        ArmedEntityRenderState state, float yRot, float xRot, CallbackInfo ci) {
        if (!(state instanceof AvatarRenderState avatar)
                || !(((RenderLayer<?, ?>) (Object) this).getParentModel() instanceof PlayerModel model)) {
            return;
        }
        if (PropHands.submit(model, avatar, poseStack, collector, light)) {
            ci.cancel();
        } else if (PropHands.submitRightArm(model, avatar, poseStack, collector, light)) {
            // Yart's prop is in the right hand even when it is empty; the left hand keeps its item.
            submitArmWithItem(state, state.leftHandItemState, state.leftHandItemStack, HumanoidArm.LEFT, poseStack,
                    collector, light);
            ci.cancel();
        }
    }
}
