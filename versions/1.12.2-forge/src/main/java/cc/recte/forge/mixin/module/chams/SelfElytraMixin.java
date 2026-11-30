package cc.recte.forge.mixin.module.chams;

import cc.recte.forge.chams.SelfVisualsRenderer;
import net.minecraft.client.model.ModelElytra;
import net.minecraft.client.renderer.entity.layers.LayerElytra;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** The local player's elytra goes through SelfVisuals with the armor. */
@Mixin(LayerElytra.class)
public abstract class SelfElytraMixin {
    @Redirect(method = "doRenderLayer(Lnet/minecraft/entity/EntityLivingBase;FFFFFFF)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/model/ModelElytra;render(Lnet/minecraft/entity/Entity;FFFFFF)V"))
    private void recte$chams$drawElytra(ModelElytra model, Entity entity, float limbSwing, float limbSwingAmount,
                                        float ageInTicks, float netHeadYaw, float headPitch, float scale) {
        if (SelfVisualsRenderer.styles(entity)) {
            SelfVisualsRenderer.drawArmor(() -> model.render(entity, limbSwing, limbSwingAmount, ageInTicks,
                    netHeadYaw, headPitch, scale));
        } else {
            model.render(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale);
        }
    }
}
