package cc.recte.forge.mixin.module.player;

import cc.recte.module.impl.player.FirstPersonHands;
import cc.recte.module.impl.player.Transform;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.entity.RenderPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** First-person hand hooks. 1.8.9 has no offhand and no left-handed option, so the hand is always the right main hand. */
@Mixin(ItemRenderer.class)
public abstract class ItemRendererMixin {
    @Inject(method = "renderItemInFirstPerson", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GlStateManager;pushMatrix()V", shift = At.Shift.AFTER))
    private void recte$offsetHand(float partialTicks, CallbackInfo ci) {
        Transform offset = FirstPersonHands.handOffset(false, false);
        if (offset != null) {
            GlStateManager.multMatrix(offset.buffer());
        }
    }

    @Inject(method = "renderItemInFirstPerson", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemRenderer;renderItem(Lnet/minecraft/entity/EntityLivingBase;"
                    + "Lnet/minecraft/item/ItemStack;"
                    + "Lnet/minecraft/client/renderer/block/model/ItemCameraTransforms$TransformType;)V"))
    private void recte$poseItem(float partialTicks, CallbackInfo ci) {
        Transform pose = FirstPersonHands.itemPose(false, false);
        if (pose != null) {
            // transformFirstPersonItem leaves the item turned 45 degrees about Y from where 1.9 and later draw it
            // from, and the pose's angles are measured there.
            GlStateManager.rotate(-45, 0, 1, 0);
            GlStateManager.multMatrix(pose.buffer());
            GlStateManager.rotate(45, 0, 1, 0);
        }
    }

    @Redirect(method = "renderPlayerArm", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/RenderPlayer;renderRightArm(Lnet/minecraft/client/entity/AbstractClientPlayer;)V"))
    private void recte$poseArm(RenderPlayer renderer, AbstractClientPlayer player) {
        Transform pose = FirstPersonHands.armPose(false);
        if (pose == null) {
            renderer.renderRightArm(player);
            return;
        }
        GlStateManager.pushMatrix();
        GlStateManager.multMatrix(pose.buffer());
        renderer.renderRightArm(player);
        GlStateManager.popMatrix();
    }
}
