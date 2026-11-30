package cc.recte.forge.mixin.module.chams;

import cc.recte.forge.chams.CrystalRenderer;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderEnderCrystal;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityEnderCrystal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** The crystal model's render calls and base choice go through Crystal Chams. */
@Mixin(RenderEnderCrystal.class)
public abstract class CrystalRenderMixin extends Render<EntityEnderCrystal> {
    private static final String recte$chams$DO_RENDER = "doRender(Lnet/minecraft/entity/item/EntityEnderCrystal;DDDFF)V";

    protected CrystalRenderMixin(RenderManager renderManager) {
        super(renderManager);
    }

    @Redirect(method = recte$chams$DO_RENDER, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/model/ModelBase;render(Lnet/minecraft/entity/Entity;FFFFFF)V"))
    private void recte$chams$renderCrystal(ModelBase model, Entity crystal, float limbSwing, float spin, float bob,
                                           float headYaw, float headPitch, float scale) {
        CrystalRenderer.drawVanilla(model, crystal, limbSwing, spin, bob, headYaw, headPitch, scale, renderOutlines);
    }

    @Redirect(method = recte$chams$DO_RENDER, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/item/EntityEnderCrystal;shouldShowBottom()Z"))
    private boolean recte$chams$showsBottom(EntityEnderCrystal crystal) {
        return CrystalRenderer.showsBottom(crystal);
    }
}
