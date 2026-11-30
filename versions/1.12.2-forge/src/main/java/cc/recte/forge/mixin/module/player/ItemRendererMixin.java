package cc.recte.forge.mixin.module.player;

import cc.recte.module.impl.player.FirstPersonHands;
import cc.recte.module.impl.player.Transform;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumHandSide;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemRenderer.class)
public abstract class ItemRendererMixin {
    private static final String RENDER_HAND = "renderItemInFirstPerson(Lnet/minecraft/client/entity/AbstractClientPlayer;"
            + "FFLnet/minecraft/util/EnumHand;FLnet/minecraft/item/ItemStack;F)V";

    @Inject(method = RENDER_HAND, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GlStateManager;pushMatrix()V", shift = At.Shift.AFTER))
    private void recte$offsetHand(AbstractClientPlayer player, float partialTicks, float pitch, EnumHand hand,
                                  float swingProgress, ItemStack stack, float equipProgress, CallbackInfo ci) {
        recte$multiply(FirstPersonHands.handOffset(hand == EnumHand.OFF_HAND, recte$isLeftArm(player, hand)));
    }

    @Inject(method = RENDER_HAND, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemRenderer;renderItemSide(Lnet/minecraft/entity/EntityLivingBase;"
                    + "Lnet/minecraft/item/ItemStack;"
                    + "Lnet/minecraft/client/renderer/block/model/ItemCameraTransforms$TransformType;Z)V"))
    private void recte$poseItem(AbstractClientPlayer player, float partialTicks, float pitch, EnumHand hand,
                                float swingProgress, ItemStack stack, float equipProgress, CallbackInfo ci) {
        recte$multiply(FirstPersonHands.itemPose(hand == EnumHand.OFF_HAND, recte$isLeftArm(player, hand)));
    }

    @Redirect(method = "renderArmFirstPerson", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/RenderPlayer;renderRightArm(Lnet/minecraft/client/entity/AbstractClientPlayer;)V"))
    private void recte$poseRightArm(RenderPlayer renderer, AbstractClientPlayer player) {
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

    @Redirect(method = "renderArmFirstPerson", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/RenderPlayer;renderLeftArm(Lnet/minecraft/client/entity/AbstractClientPlayer;)V"))
    private void recte$poseLeftArm(RenderPlayer renderer, AbstractClientPlayer player) {
        Transform pose = FirstPersonHands.armPose(true);
        if (pose == null) {
            renderer.renderLeftArm(player);
            return;
        }
        GlStateManager.pushMatrix();
        GlStateManager.multMatrix(pose.buffer());
        renderer.renderLeftArm(player);
        GlStateManager.popMatrix();
    }

    @Unique
    private static boolean recte$isLeftArm(AbstractClientPlayer player, EnumHand hand) {
        EnumHandSide mainArm = player.getPrimaryHand();
        return (hand == EnumHand.MAIN_HAND ? mainArm : mainArm.opposite()) == EnumHandSide.LEFT;
    }

    @Unique
    private static void recte$multiply(Transform transform) {
        if (transform != null) {
            GlStateManager.multMatrix(transform.buffer());
        }
    }
}
