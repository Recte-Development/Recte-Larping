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
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemRenderer.class)
public abstract class ItemRendererMixin {
    private static final String recte$player$RENDER_HAND =
            "renderItemInFirstPerson(Lnet/minecraft/client/entity/AbstractClientPlayer;"
                    + "FFLnet/minecraft/util/EnumHand;FLnet/minecraft/item/ItemStack;F)V";

    @Shadow
    private void transformSideFirstPerson(EnumHandSide hand, float equipProgress) {
        throw new AssertionError();
    }

    @Shadow
    private void transformFirstPerson(EnumHandSide hand, float swingProgress) {
        throw new AssertionError();
    }

    @Inject(method = recte$player$RENDER_HAND, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GlStateManager;pushMatrix()V", shift = At.Shift.AFTER))
    private void recte$player$offsetHand(AbstractClientPlayer player, float partialTicks, float pitch, EnumHand hand,
                                         float swingProgress, ItemStack stack, float equipProgress, CallbackInfo ci) {
        recte$player$multiply(FirstPersonHands.handOffset(hand == EnumHand.OFF_HAND,
                recte$player$isLeftArm(player, hand)));
    }

    // The swing translation of an item that is not in use: ordinal 3, after three in the bow case.
    @Redirect(method = recte$player$RENDER_HAND, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GlStateManager;translate(FFF)V", ordinal = 3))
    private void recte$player$swingOffset(float x, float y, float z, AbstractClientPlayer player, float partialTicks,
                                          float pitch, EnumHand hand, float swingProgress, ItemStack stack,
                                          float equipProgress) {
        if (!FirstPersonHands.replacesSwing(hand == EnumHand.OFF_HAND)) {
            GlStateManager.translate(x, y, z);
        }
    }

    // The arm position of an item that is not in use: ordinal 4, after the four item-use cases.
    @Redirect(method = recte$player$RENDER_HAND, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemRenderer;transformSideFirstPerson(Lnet/minecraft/util/EnumHandSide;F)V",
            ordinal = 4))
    private void recte$player$armPosition(ItemRenderer renderer, EnumHandSide side, float equip,
                                          AbstractClientPlayer player, float partialTicks, float pitch, EnumHand hand,
                                          float swingProgress, ItemStack stack, float equipProgress) {
        if (!FirstPersonHands.replacesSwing(hand == EnumHand.OFF_HAND)) {
            transformSideFirstPerson(side, equip);
        }
    }

    @Redirect(method = recte$player$RENDER_HAND, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemRenderer;transformFirstPerson(Lnet/minecraft/util/EnumHandSide;F)V"))
    private void recte$player$swing(ItemRenderer renderer, EnumHandSide side, float swing, AbstractClientPlayer player,
                                    float partialTicks, float pitch, EnumHand hand, float swingProgress,
                                    ItemStack stack, float equipProgress) {
        if (FirstPersonHands.replacesSwing(hand == EnumHand.OFF_HAND)) {
            GlStateManager.multMatrix(FirstPersonHands.swing(side == EnumHandSide.LEFT, swing).buffer());
        } else {
            transformFirstPerson(side, swing);
        }
    }

    @Inject(method = recte$player$RENDER_HAND, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemRenderer;renderItemSide(Lnet/minecraft/entity/EntityLivingBase;"
                    + "Lnet/minecraft/item/ItemStack;"
                    + "Lnet/minecraft/client/renderer/block/model/ItemCameraTransforms$TransformType;Z)V"))
    private void recte$player$poseItem(AbstractClientPlayer player, float partialTicks, float pitch, EnumHand hand,
                                       float swingProgress, ItemStack stack, float equipProgress, CallbackInfo ci) {
        recte$player$multiply(FirstPersonHands.itemPose(hand == EnumHand.OFF_HAND, recte$player$isLeftArm(player, hand),
                player.ticksExisted + partialTicks));
    }

    @Redirect(method = "renderArmFirstPerson", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/RenderPlayer;renderRightArm(Lnet/minecraft/client/entity/AbstractClientPlayer;)V"))
    private void recte$player$poseRightArm(RenderPlayer renderer, AbstractClientPlayer player) {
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
    private void recte$player$poseLeftArm(RenderPlayer renderer, AbstractClientPlayer player) {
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
    private static boolean recte$player$isLeftArm(AbstractClientPlayer player, EnumHand hand) {
        EnumHandSide mainArm = player.getPrimaryHand();
        return (hand == EnumHand.MAIN_HAND ? mainArm : mainArm.opposite()) == EnumHandSide.LEFT;
    }

    @Unique
    private static void recte$player$multiply(Transform transform) {
        if (transform != null) {
            GlStateManager.multMatrix(transform.buffer());
        }
    }
}
