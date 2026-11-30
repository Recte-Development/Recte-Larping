package cc.recte.forge.mixin.module.anim;

import cc.recte.forge.anim.PropHands;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.client.renderer.entity.layers.LayerHeldItem;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHandSide;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Emote and Yart props take the local player's hands in place of the held items. */
@Mixin(LayerHeldItem.class)
public abstract class PropHandsMixin {
    @Shadow
    @Final
    protected RenderLivingBase<?> livingEntityRenderer;

    @Shadow
    private void renderHeldItem(EntityLivingBase entity, ItemStack stack, ItemCameraTransforms.TransformType type,
                                EnumHandSide side) {
    }

    @Inject(method = "doRenderLayer", at = @At("HEAD"), cancellable = true)
    private void recte$anim$renderProps(EntityLivingBase entity, float limbSwing, float limbSwingAmount,
                                        float partialTicks, float ageInTicks, float netHeadYaw, float headPitch,
                                        float scale, CallbackInfo ci) {
        if (!(livingEntityRenderer.getMainModel() instanceof ModelPlayer)) {
            return;
        }
        ModelPlayer model = (ModelPlayer) livingEntityRenderer.getMainModel();
        if (PropHands.render(model, entity)) {
            ci.cancel();
        } else if (PropHands.renderRightArm(model, entity)) {
            // Yart's prop is in the right hand even when it is empty; the left hand keeps its item.
            ItemStack left = entity.getPrimaryHand() == EnumHandSide.RIGHT ? entity.getHeldItemOffhand()
                    : entity.getHeldItemMainhand();
            if (!left.isEmpty()) {
                GlStateManager.pushMatrix();
                renderHeldItem(entity, left, ItemCameraTransforms.TransformType.THIRD_PERSON_LEFT_HAND,
                        EnumHandSide.LEFT);
                GlStateManager.popMatrix();
            }
            ci.cancel();
        }
    }
}
