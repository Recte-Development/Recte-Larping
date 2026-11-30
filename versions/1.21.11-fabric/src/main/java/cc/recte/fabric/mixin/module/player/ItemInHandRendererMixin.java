package cc.recte.fabric.mixin.module.player;

import cc.recte.module.impl.ViewModel;
import cc.recte.module.impl.player.ChatHandEditor;
import cc.recte.module.impl.player.FirstPersonHands;
import cc.recte.module.impl.player.HandBounds;
import cc.recte.module.impl.player.Transform;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwingAnimationType;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {
    @Unique
    private final Matrix4f recte$player$matrix = new Matrix4f();
    @Unique
    private final Matrix4f recte$player$toView = new Matrix4f();
    @Unique
    private final Vector3f recte$player$point = new Vector3f();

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
        ChatHandEditor editor = ViewModel.chatEditor();
        if (editor != null) {
            recte$player$trackArm(editor.bounds(), renderer.getModel(), poseStack, leftArm);
        }
        poseStack.popPose();
    }

    @WrapOperation(method = "renderItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;"
                    + "Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"))
    private void recte$player$trackItem(ItemStackRenderState item, PoseStack poseStack, SubmitNodeCollector collector,
                                        int light, int overlay, int outline, Operation<Void> original,
                                        @Local(argsOnly = true) LivingEntity entity,
                                        @Local(argsOnly = true) ItemDisplayContext context) {
        original.call(item, poseStack, collector, light, overlay, outline);
        ChatHandEditor editor = ViewModel.chatEditor();
        if (editor == null || !context.firstPerson() || entity != Minecraft.getInstance().player) {
            return;
        }
        HandBounds bounds = editor.bounds();
        boolean leftArm = context.leftHand();
        boolean offhand = leftArm != (entity.getMainArm() == HumanoidArm.LEFT);
        Matrix4f toView = recte$player$toView.set(RenderSystem.getModelViewStack()).mul(poseStack.last().pose());
        Vector3f view = recte$player$point;
        item.visitExtents(point -> {
            toView.transformPosition(point, view);
            bounds.add(offhand, leftArm, view.x, view.y, view.z);
        });
    }

    /** The arm of an empty main hand, or of the hand holding a map on its own. */
    @Unique
    private void recte$player$trackArm(HandBounds bounds, PlayerModel model, PoseStack poseStack, boolean leftArm) {
        ModelPart arm = leftArm ? model.leftArm : model.rightArm;
        boolean offhand = leftArm != (Minecraft.getInstance().player.getMainArm() == HumanoidArm.LEFT);
        Matrix4f toView = recte$player$toView.set(RenderSystem.getModelViewStack());
        Vector3f view = recte$player$point;
        arm.getExtentsForGui(poseStack, point -> {
            toView.transformPosition(point, view);
            bounds.add(offhand, leftArm, view.x, view.y, view.z);
        });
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
