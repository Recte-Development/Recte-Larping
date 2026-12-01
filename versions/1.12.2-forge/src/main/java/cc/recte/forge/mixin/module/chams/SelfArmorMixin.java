package cc.recte.forge.mixin.module.chams;

import cc.recte.forge.chams.SelfVisualsRenderer;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.entity.layers.LayerArmorBase;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** The local player's armor goes through SelfVisuals; its glint is drawn after, as vanilla draws it. */
@Mixin(LayerArmorBase.class)
public abstract class SelfArmorMixin {
    @Redirect(method = "renderArmorLayer(Lnet/minecraft/entity/EntityLivingBase;FFFFFFF"
            + "Lnet/minecraft/inventory/EntityEquipmentSlot;)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/model/ModelBase;render(Lnet/minecraft/entity/Entity;FFFFFF)V"))
    private void recte$chams$drawArmor(ModelBase model, Entity entity, float limbSwing, float limbSwingAmount,
                                       float ageInTicks, float netHeadYaw, float headPitch, float scale) {
        if (SelfVisualsRenderer.styles(entity)) {
            SelfVisualsRenderer.drawArmor(() -> model.render(entity, limbSwing, limbSwingAmount, ageInTicks,
                    netHeadYaw, headPitch, scale));
        } else {
            model.render(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale);
        }
    }
}
