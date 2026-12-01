package cc.recte.forge.mixin.module.chams;

import cc.recte.forge.chams.CrystalRenderer;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.tileentity.RenderEnderCrystal;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** The crystal model's render call goes through Crystal Chams. */
@Mixin(RenderEnderCrystal.class)
public abstract class CrystalRenderMixin {
    @Redirect(method = "doRender(Lnet/minecraft/entity/item/EntityEnderCrystal;DDDFF)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/model/ModelBase;render(Lnet/minecraft/entity/Entity;FFFFFF)V"))
    private void recte$chams$renderCrystal(ModelBase model, Entity crystal, float limbSwing, float spin, float bob,
                                           float headYaw, float headPitch, float scale) {
        CrystalRenderer.drawVanilla(model, ((ModelEnderCrystalAccessor) model).recte$chams$base(), crystal,
                limbSwing, spin, bob, headYaw, headPitch, scale);
    }
}
