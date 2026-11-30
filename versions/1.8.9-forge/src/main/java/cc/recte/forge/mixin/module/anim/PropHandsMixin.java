package cc.recte.forge.mixin.module.anim;

import cc.recte.forge.anim.PropHands;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.renderer.entity.RendererLivingEntity;
import net.minecraft.client.renderer.entity.layers.LayerHeldItem;
import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Emote and Yart props take the local player's hand in place of the held item. */
@Mixin(LayerHeldItem.class)
public abstract class PropHandsMixin {
    @Shadow
    @Final
    private RendererLivingEntity<?> livingEntityRenderer;

    @Inject(method = "doRenderLayer", at = @At("HEAD"), cancellable = true)
    private void recte$anim$renderProps(EntityLivingBase entity, float limbSwing, float limbSwingAmount,
                                        float partialTicks, float ageInTicks, float netHeadYaw, float headPitch,
                                        float scale, CallbackInfo ci) {
        if (!(livingEntityRenderer.getMainModel() instanceof ModelPlayer)) {
            return;
        }
        ModelPlayer model = (ModelPlayer) livingEntityRenderer.getMainModel();
        if (PropHands.render(model, entity) || PropHands.renderRightArm(model, entity)) {
            ci.cancel();
        }
    }
}
