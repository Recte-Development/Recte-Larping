package cc.recte.fabric.mixin.module.player;

import cc.recte.module.impl.player.FirstPersonHands;
import cc.recte.module.impl.player.Transform;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {
    @Unique
    private final Matrix4f recte$matrix = new Matrix4f();

    @Inject(method = "renderArmWithItem", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V", shift = At.Shift.AFTER))
    private void recte$offsetHand(AbstractClientPlayer player, float partialTick, float pitch, InteractionHand hand,
                                  float swingProgress, ItemStack stack, float equipProgress, PoseStack poseStack,
                                  SubmitNodeCollector collector, int light, CallbackInfo ci) {
        recte$multiply(poseStack,
                FirstPersonHands.handOffset(hand == InteractionHand.OFF_HAND, recte$isLeftArm(player, hand)));
    }

    @Inject(method = "renderArmWithItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderItem(Lnet/minecraft/world/entity/LivingEntity;"
                    + "Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;"
                    + "Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;I)V"))
    private void recte$poseItem(AbstractClientPlayer player, float partialTick, float pitch, InteractionHand hand,
                                float swingProgress, ItemStack stack, float equipProgress, PoseStack poseStack,
                                SubmitNodeCollector collector, int light, CallbackInfo ci) {
        recte$multiply(poseStack,
                FirstPersonHands.itemPose(hand == InteractionHand.OFF_HAND, recte$isLeftArm(player, hand)));
    }

    @WrapOperation(method = "renderPlayerArm", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/player/AvatarRenderer;renderRightHand(Lcom/mojang/blaze3d/vertex/PoseStack;"
                    + "Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/resources/Identifier;Z)V"))
    private void recte$poseRightArm(AvatarRenderer<?> renderer, PoseStack poseStack, SubmitNodeCollector collector,
                                    int light, Identifier skin, boolean sleeve, Operation<Void> original) {
        recte$drawArm(renderer, poseStack, collector, light, skin, sleeve, original, false);
    }

    @WrapOperation(method = "renderPlayerArm", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/player/AvatarRenderer;renderLeftHand(Lcom/mojang/blaze3d/vertex/PoseStack;"
                    + "Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/resources/Identifier;Z)V"))
    private void recte$poseLeftArm(AvatarRenderer<?> renderer, PoseStack poseStack, SubmitNodeCollector collector,
                                   int light, Identifier skin, boolean sleeve, Operation<Void> original) {
        recte$drawArm(renderer, poseStack, collector, light, skin, sleeve, original, true);
    }

    @Unique
    private void recte$drawArm(AvatarRenderer<?> renderer, PoseStack poseStack, SubmitNodeCollector collector,
                               int light, Identifier skin, boolean sleeve, Operation<Void> original, boolean leftArm) {
        Transform pose = FirstPersonHands.armPose(leftArm);
        if (pose == null) {
            original.call(renderer, poseStack, collector, light, skin, sleeve);
            return;
        }
        poseStack.pushPose();
        recte$multiply(poseStack, pose);
        original.call(renderer, poseStack, collector, light, skin, sleeve);
        poseStack.popPose();
    }

    @Unique
    private void recte$multiply(PoseStack poseStack, Transform transform) {
        if (transform != null) {
            poseStack.mulPose(recte$matrix.set(transform.buffer()));
        }
    }

    @Unique
    private static boolean recte$isLeftArm(AbstractClientPlayer player, InteractionHand hand) {
        HumanoidArm mainArm = player.getMainArm();
        return (hand == InteractionHand.MAIN_HAND ? mainArm : mainArm.getOpposite()) == HumanoidArm.LEFT;
    }
}
