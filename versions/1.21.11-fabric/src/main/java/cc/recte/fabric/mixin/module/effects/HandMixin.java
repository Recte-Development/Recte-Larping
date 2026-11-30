package cc.recte.fabric.mixin.module.effects;

import cc.recte.fabric.effects.HandTrails;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
public abstract class HandMixin {
    @Inject(method = "renderHandsWithItems", at = @At("HEAD"))
    private void recte$effects$beginHands(float partialTicks, PoseStack poseStack, SubmitNodeCollector collector,
                                  LocalPlayer player, int light, CallbackInfo ci) {
        HandTrails.begin(partialTicks);
    }

    /** Before the hand pass draws what was submitted, so the trails draw with it. */
    @Inject(method = "renderHandsWithItems", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher;renderAllFeatures()V"))
    private void recte$effects$submitHandTrails(float partialTicks, PoseStack poseStack, SubmitNodeCollector collector,
                                        LocalPlayer player, int light, CallbackInfo ci) {
        HandTrails.end(collector);
    }

    @Inject(method = "renderArmWithItem", at = @At("HEAD"))
    private void recte$effects$beginHand(AbstractClientPlayer player, float partialTicks, float pitch, InteractionHand hand,
                                 float swingProgress, ItemStack stack, float equipProgress, PoseStack poseStack,
                                 SubmitNodeCollector collector, int light, CallbackInfo ci) {
        HandTrails.beginHand(hand, swingProgress, stack);
    }

    @Inject(method = "renderArmWithItem", at = @At("RETURN"))
    private void recte$effects$endHand(AbstractClientPlayer player, float partialTicks, float pitch, InteractionHand hand,
                               float swingProgress, ItemStack stack, float equipProgress, PoseStack poseStack,
                               SubmitNodeCollector collector, int light, CallbackInfo ci) {
        HandTrails.endHand();
    }
}
