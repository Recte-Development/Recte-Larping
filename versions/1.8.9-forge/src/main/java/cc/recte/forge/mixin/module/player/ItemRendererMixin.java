package cc.recte.forge.mixin.module.player;

import cc.recte.module.impl.player.FirstPersonHands;
import cc.recte.module.impl.player.Transform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.entity.RenderPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** First-person hand hooks. 1.8.9 has no offhand and no left-handed option, so the hand is always the right main hand. */
@Mixin(ItemRenderer.class)
public abstract class ItemRendererMixin {
    @Shadow
    private void doItemUsedTransformations(float swingProgress) {
        throw new AssertionError();
    }

    @Shadow
    private void transformFirstPersonItem(float equipProgress, float swingProgress) {
        throw new AssertionError();
    }

    @Inject(method = "renderItemInFirstPerson", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GlStateManager;pushMatrix()V", shift = At.Shift.AFTER))
    private void recte$player$offsetHand(float partialTicks, CallbackInfo ci) {
        Transform offset = FirstPersonHands.handOffset(false, false);
        if (offset != null) {
            GlStateManager.multMatrix(offset.buffer());
        }
    }

    @Redirect(method = "renderItemInFirstPerson", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemRenderer;doItemUsedTransformations(F)V"))
    private void recte$player$swingOffset(ItemRenderer renderer, float swingProgress) {
        if (!FirstPersonHands.replacesSwing(false)) {
            doItemUsedTransformations(swingProgress);
        }
    }

    // Ordinal 4 is the item that is not in use, after the four item-use cases.
    @Redirect(method = "renderItemInFirstPerson", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemRenderer;transformFirstPersonItem(FF)V", ordinal = 4))
    private void recte$player$swing(ItemRenderer renderer, float equipProgress, float swingProgress) {
        if (!FirstPersonHands.replacesSwing(false)) {
            transformFirstPersonItem(equipProgress, swingProgress);
            return;
        }
        GlStateManager.multMatrix(FirstPersonHands.swing(false, swingProgress).buffer());
        // transformFirstPersonItem ends with these, and 1.8.9's first-person item models expect them.
        GlStateManager.rotate(45, 0, 1, 0);
        GlStateManager.scale(0.4F, 0.4F, 0.4F);
    }

    // Ordinal 2 is the BLOCK case, where vanilla passes a swing progress of 0.
    @Redirect(method = "renderItemInFirstPerson", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemRenderer;transformFirstPersonItem(FF)V", ordinal = 2))
    private void recte$player$blockSwing(ItemRenderer renderer, float equipProgress, float swingProgress,
                                         float partialTicks) {
        transformFirstPersonItem(equipProgress, FirstPersonHands.swingsWhileBlocking()
                ? Minecraft.getMinecraft().thePlayer.getSwingProgress(partialTicks)
                : swingProgress);
    }

    @Inject(method = "renderItemInFirstPerson", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemRenderer;renderItem(Lnet/minecraft/entity/EntityLivingBase;"
                    + "Lnet/minecraft/item/ItemStack;"
                    + "Lnet/minecraft/client/renderer/block/model/ItemCameraTransforms$TransformType;)V"))
    private void recte$player$poseItem(float partialTicks, CallbackInfo ci) {
        Transform pose = FirstPersonHands.itemPose(false, false,
                Minecraft.getMinecraft().thePlayer.ticksExisted + partialTicks);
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
    private void recte$player$poseArm(RenderPlayer renderer, AbstractClientPlayer player) {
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
