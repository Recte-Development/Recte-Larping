package cc.recte.fabric.mixin.module.cosmetic;

import cc.recte.fabric.cosmetic.KnifeHandRenderer;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemInHandRenderer.class)
public abstract class KnifeHandMixin {
    /**
     * A drawn sword skin replaces the whole hand, so vanilla's arm, item and swing, and the other hooks inside
     * renderArmWithItem, are skipped together for it.
     */
    @WrapOperation(method = "renderHandsWithItems", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderArmWithItem(Lnet/minecraft/client/player/AbstractClientPlayer;"
                    + "FFLnet/minecraft/world/InteractionHand;FLnet/minecraft/world/item/ItemStack;F"
                    + "Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;I)V"))
    private void recte$cosmetics$drawSwordSkin(ItemInHandRenderer renderer, AbstractClientPlayer player,
                                               float partialTick, float pitch, InteractionHand hand, float attack,
                                               ItemStack stack, float equip, PoseStack poseStack,
                                               SubmitNodeCollector collector, int light, Operation<Void> original) {
        if (!KnifeHandRenderer.render(player, hand, attack, stack, equip, partialTick, poseStack, collector, light)) {
            original.call(renderer, player, partialTick, pitch, hand, attack, stack, equip, poseStack, collector,
                    light);
        }
    }
}
