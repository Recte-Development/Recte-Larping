package cc.recte.fabric.mixin.module.chams;

import cc.recte.fabric.chams.SelfVisualsRenderer;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * SelfVisuals on the first-person hands: styled arms and items are recorded as they are submitted and drawn under
 * the material just before the hand pass draws the rest.
 */
@Mixin(ItemInHandRenderer.class)
public abstract class SelfHandsMixin {
    @Inject(method = "renderHandsWithItems", at = @At("HEAD"))
    private void recte$chams$beginSelfHands(float partialTick, PoseStack poseStack, SubmitNodeCollector collector,
                                            LocalPlayer player, int light, CallbackInfo ci) {
        SelfVisualsRenderer.beginHands();
    }

    @Inject(method = "renderHandsWithItems", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher;renderAllFeatures()V"))
    private void recte$chams$drawSelfHands(float partialTick, PoseStack poseStack, SubmitNodeCollector collector,
                                           LocalPlayer player, int light, CallbackInfo ci) {
        SelfVisualsRenderer.drawHands();
    }

    @Inject(method = "renderHandsWithItems", at = @At("RETURN"))
    private void recte$chams$endSelfHands(float partialTick, PoseStack poseStack, SubmitNodeCollector collector,
                                          LocalPlayer player, int light, CallbackInfo ci) {
        SelfVisualsRenderer.endHands();
    }

    @WrapOperation(method = "renderItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit("
                    + "Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"))
    private void recte$chams$submitSelfItem(ItemStackRenderState state, PoseStack poseStack,
                                            SubmitNodeCollector collector, int light, int overlay, int outline,
                                            Operation<Void> original) {
        original.call(state, poseStack, SelfVisualsRenderer.handCollector(collector), light, overlay, outline);
    }
}
