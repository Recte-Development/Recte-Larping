package cc.recte.fabric.mixin.module.chams;

import cc.recte.fabric.chams.FlameHandsRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Flame Hands where each first-person hand is drawn: a held item, an empty main arm or an arm holding a map, and
 * each arm of a map held in both hands. A priority below the default puts the item hook ahead of ViewModel's item
 * pose at the same call, so the flames sit in the item's frame before it is turned.
 */
@Mixin(value = ItemInHandRenderer.class, priority = 900)
public abstract class FlameHandsMixin {
    @Inject(method = "renderArmWithItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderItem(Lnet/minecraft/world/entity/LivingEntity;"
                    + "Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;"
                    + "Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;I)V"))
    private void recte$chams$itemFlames(AbstractClientPlayer player, float partialTick, float pitch,
                                        InteractionHand hand, float swingProgress, ItemStack stack,
                                        float equipProgress, PoseStack poseStack, SubmitNodeCollector collector,
                                        int light, CallbackInfo ci) {
        boolean mainHand = hand == InteractionHand.MAIN_HAND;
        HumanoidArm arm = mainHand ? player.getMainArm() : player.getMainArm().getOpposite();
        FlameHandsRenderer.emit(poseStack, collector, arm == HumanoidArm.LEFT, mainHand, true);
    }

    @Inject(method = "renderPlayerArm", at = @At("TAIL"))
    private void recte$chams$armFlames(PoseStack poseStack, SubmitNodeCollector collector, int light,
                                       float equipProgress, float swingProgress, HumanoidArm arm, CallbackInfo ci) {
        LocalPlayer player = Minecraft.getInstance().player;
        boolean mainArm = arm == player.getMainArm();
        ItemStack held = mainArm ? player.getMainHandItem() : player.getOffhandItem();
        FlameHandsRenderer.emitFromFist(poseStack, collector, arm == HumanoidArm.LEFT, mainArm, !held.isEmpty());
    }

    @Inject(method = "renderMapHand", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/vertex/PoseStack;popPose()V"))
    private void recte$chams$mapArmFlames(PoseStack poseStack, SubmitNodeCollector collector, int light,
                                          HumanoidArm arm, CallbackInfo ci) {
        FlameHandsRenderer.emitFromFist(poseStack, collector, arm == HumanoidArm.LEFT,
                arm == Minecraft.getInstance().player.getMainArm(), true);
    }
}
