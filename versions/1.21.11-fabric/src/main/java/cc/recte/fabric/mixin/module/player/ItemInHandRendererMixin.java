package cc.recte.fabric.mixin.module.player;

import cc.recte.module.impl.player.FirstPersonHands;
import cc.recte.module.impl.player.Transform;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwingAnimationType;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {
    @Unique
    private final Matrix4f recte$player$matrix = new Matrix4f();

    @Inject(method = "renderArmWithItem", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V", shift = At.Shift.AFTER))
    private void recte$player$offsetHand(AbstractClientPlayer player, float partialTick, float pitch,
                                         InteractionHand hand, float swingProgress, ItemStack stack,
                                         float equipProgress, PoseStack poseStack, SubmitNodeCollector collector,
                                         int light, CallbackInfo ci) {
        recte$player$multiply(poseStack,
                FirstPersonHands.handOffset(hand == InteractionHand.OFF_HAND, recte$player$isLeftArm(player, hand)));
    }

    @Inject(method = "renderArmWithItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderItem(Lnet/minecraft/world/entity/LivingEntity;"
                    + "Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;"
                    + "Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;I)V"))
    private void recte$player$poseItem(AbstractClientPlayer player, float partialTick, float pitch,
                                       InteractionHand hand, float swingProgress, ItemStack stack, float equipProgress,
                                       PoseStack poseStack, SubmitNodeCollector collector, int light, CallbackInfo ci) {
        recte$player$multiply(poseStack, FirstPersonHands.itemPose(hand == InteractionHand.OFF_HAND,
                recte$player$isLeftArm(player, hand), player.tickCount + partialTick));
    }

    // Ordinal 4 is the arm position of an item that is neither in use nor riptiding. Whacking items get theirs
    // from the swing preset instead, in recte$player$swing.
    @WrapOperation(method = "renderArmWithItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;applyItemArmTransform(Lcom/mojang/blaze3d/vertex/PoseStack;"
                    + "Lnet/minecraft/world/entity/HumanoidArm;F)V", ordinal = 4))
    private void recte$player$armPosition(ItemInHandRenderer renderer, PoseStack poseStack, HumanoidArm arm,
                                          float equipProgress, Operation<Void> original,
                                          @Local(argsOnly = true) InteractionHand hand,
                                          @Local(argsOnly = true) ItemStack stack) {
        if (!FirstPersonHands.replacesSwing(hand == InteractionHand.OFF_HAND)
                || stack.getSwingAnimation().type() != SwingAnimationType.WHACK) {
            original.call(renderer, poseStack, arm, equipProgress);
        }
    }

    // Ordinal 2 is the swing of a whacking item that is not in use.
    @WrapOperation(method = "renderArmWithItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;swingArm(FLcom/mojang/blaze3d/vertex/PoseStack;"
                    + "ILnet/minecraft/world/entity/HumanoidArm;)V", ordinal = 2))
    private void recte$player$swing(ItemInHandRenderer renderer, float swingProgress, PoseStack poseStack, int side,
                                    HumanoidArm arm, Operation<Void> original,
                                    @Local(argsOnly = true) InteractionHand hand) {
        if (FirstPersonHands.replacesSwing(hand == InteractionHand.OFF_HAND)) {
            recte$player$multiply(poseStack, FirstPersonHands.swing(arm == HumanoidArm.LEFT, swingProgress));
        } else {
            original.call(renderer, swingProgress, poseStack, side, arm);
        }
    }

    @WrapOperation(method = "renderPlayerArm", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/player/AvatarRenderer;renderRightHand(Lcom/mojang/blaze3d/vertex/PoseStack;"
                    + "Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/resources/Identifier;Z)V"))
    private void recte$player$poseRightArm(AvatarRenderer<?> renderer, PoseStack poseStack,
                                           SubmitNodeCollector collector, int light, Identifier skin, boolean sleeve,
                                           Operation<Void> original) {
        recte$player$drawArm(renderer, poseStack, collector, light, skin, sleeve, original, false);
    }

    @WrapOperation(method = "renderPlayerArm", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/player/AvatarRenderer;renderLeftHand(Lcom/mojang/blaze3d/vertex/PoseStack;"
                    + "Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/resources/Identifier;Z)V"))
    private void recte$player$poseLeftArm(AvatarRenderer<?> renderer, PoseStack poseStack,
                                          SubmitNodeCollector collector, int light, Identifier skin, boolean sleeve,
                                          Operation<Void> original) {
        recte$player$drawArm(renderer, poseStack, collector, light, skin, sleeve, original, true);
    }

    @Unique
    private void recte$player$drawArm(AvatarRenderer<?> renderer, PoseStack poseStack, SubmitNodeCollector collector,
                                      int light, Identifier skin, boolean sleeve, Operation<Void> original,
                                      boolean leftArm) {
        Transform pose = FirstPersonHands.armPose(leftArm);
        if (pose == null) {
            original.call(renderer, poseStack, collector, light, skin, sleeve);
            return;
        }
        poseStack.pushPose();
        recte$player$multiply(poseStack, pose);
        original.call(renderer, poseStack, collector, light, skin, sleeve);
        poseStack.popPose();
    }

    @Unique
    private void recte$player$multiply(PoseStack poseStack, Transform transform) {
        if (transform != null) {
            poseStack.mulPose(recte$player$matrix.set(transform.buffer()));
        }
    }

    @Unique
    private static boolean recte$player$isLeftArm(AbstractClientPlayer player, InteractionHand hand) {
        HumanoidArm mainArm = player.getMainArm();
        return (hand == InteractionHand.MAIN_HAND ? mainArm : mainArm.getOpposite()) == HumanoidArm.LEFT;
    }
}
