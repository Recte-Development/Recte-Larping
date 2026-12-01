package cc.recte.forge.mixin.module.chams;

import cc.recte.forge.chams.SelfVisualsRenderer;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.renderer.entity.layers.LayerCape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** The local player's cape goes through SelfVisuals. */
@Mixin(LayerCape.class)
public abstract class SelfCapeMixin {
    @Redirect(method = "doRenderLayer(Lnet/minecraft/client/entity/AbstractClientPlayer;FFFFFFF)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/ModelPlayer;renderCape(F)V"))
    private void recte$chams$drawCape(ModelPlayer model, float scale, AbstractClientPlayer player, float limbSwing,
                                      float limbSwingAmount, float partialTicks, float ageInTicks, float netHeadYaw,
                                      float headPitch, float layerScale) {
        if (SelfVisualsRenderer.styles(player)) {
            SelfVisualsRenderer.drawCape(() -> model.renderCape(scale));
        } else {
            model.renderCape(scale);
        }
    }
}
