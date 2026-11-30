package cc.recte.fabric.mixin.module.anim;

import cc.recte.fabric.anim.PropHands;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Yart's prop in first person: while a hit holds it up it replaces the main hand, item and arm; around that, the
 * hand's item sinks out of the way. Wrapping the whole method keeps other hooks inside it paired.
 */
@Mixin(ItemInHandRenderer.class)
public abstract class HitPropViewMixin {
    @WrapMethod(method = "renderArmWithItem")
    private void recte$anim$showHitProp(AbstractClientPlayer player, float partialTicks, float pitch,
                                        InteractionHand hand, float swingProgress, ItemStack stack, float equipProgress,
                                        PoseStack poseStack, SubmitNodeCollector collector, int light,
                                        Operation<Void> original) {
        boolean mainHand = hand == InteractionHand.MAIN_HAND && player == Minecraft.getInstance().player;
        if (PropHands.firstPerson(mainHand, player.getMainArm() == HumanoidArm.RIGHT, partialTicks, poseStack,
                collector, light)) {
            return;
        }
        float[] sink = mainHand ? PropHands.loweredItem(partialTicks) : null;
        if (sink == null) {
            original.call(player, partialTicks, pitch, hand, swingProgress, stack, equipProgress, poseStack, collector,
                    light);
            return;
        }
        poseStack.pushPose();
        poseStack.translate(0f, sink[0], sink[1]);
        original.call(player, partialTicks, pitch, hand, swingProgress, stack, equipProgress, poseStack, collector,
                light);
        poseStack.popPose();
    }
}
