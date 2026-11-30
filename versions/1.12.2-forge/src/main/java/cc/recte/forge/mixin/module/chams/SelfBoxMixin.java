package cc.recte.forge.mixin.module.chams;

import cc.recte.forge.chams.SelfVisualsRenderer;
import net.minecraft.client.model.ModelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Liquid Glass measures each face's edges from the bounds of the box being drawn. */
@Mixin(ModelRenderer.class)
public abstract class SelfBoxMixin {
    @Inject(method = "render(F)V", at = @At("HEAD"))
    private void recte$chams$box(float scale, CallbackInfo ci) {
        SelfVisualsRenderer.box((ModelRenderer) (Object) this, scale);
    }
}
