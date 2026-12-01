package cc.recte.fabric.mixin.module.cosmetic;

import cc.recte.fabric.cosmetic.CharacterView;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Held items go to the hands of the character that Player Model shows in place of your body. */
@Mixin(ItemInHandLayer.class)
public abstract class ItemInHandLayerMixin {
    @WrapOperation(method = "submitArmWithItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/model/ArmedModel;translateToHand(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;)V"))
    private void recte$cosmetics$toCharacterHand(ArmedModel<EntityRenderState> model, EntityRenderState state,
            HumanoidArm arm, PoseStack poseStack, Operation<Void> original) {
        if (state instanceof AvatarRenderState avatar && CharacterView.owns(avatar)) {
            CharacterView.toHand(avatar, arm, poseStack);
        } else {
            original.call(model, state, arm, poseStack);
        }
    }
}
