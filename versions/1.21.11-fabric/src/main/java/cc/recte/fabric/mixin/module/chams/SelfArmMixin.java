package cc.recte.fabric.mixin.module.chams;

import cc.recte.fabric.chams.SelfVisualsRenderer;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** SelfVisuals' First Person Arms take the arm the hand pass submits and draw it under the material. */
@Mixin(AvatarRenderer.class)
public abstract class SelfArmMixin {
    @WrapOperation(method = "renderHand", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModelPart("
                    + "Lnet/minecraft/client/model/geom/ModelPart;Lcom/mojang/blaze3d/vertex/PoseStack;"
                    + "Lnet/minecraft/client/renderer/rendertype/RenderType;II"
                    + "Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;)V"))
    private void recte$chams$submitArm(SubmitNodeCollector collector, ModelPart arm, PoseStack poseStack,
                                       RenderType renderType, int light, int overlay, TextureAtlasSprite sprite,
                                       Operation<Void> original) {
        if (!SelfVisualsRenderer.recordsArm(arm, poseStack, renderType, light)) {
            original.call(collector, arm, poseStack, renderType, light, overlay, sprite);
        }
    }
}
