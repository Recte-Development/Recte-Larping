package cc.recte.forge.mixin.module.chams;

import cc.recte.forge.chams.SelfVisualsRenderer;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.client.resources.model.IBakedModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** An item's glint over a SelfVisuals copy draws with the fixed pipeline, and not at all over a mask's copy. */
@Mixin(RenderItem.class)
public abstract class SelfGlintMixin {
    @Inject(method = "renderEffect", at = @At("HEAD"), cancellable = true)
    private void recte$chams$beginGlint(IBakedModel model, CallbackInfo ci) {
        if (SelfVisualsRenderer.beginGlint()) {
            ci.cancel();
        }
    }

    @Inject(method = "renderEffect", at = @At("RETURN"))
    private void recte$chams$endGlint(IBakedModel model, CallbackInfo ci) {
        SelfVisualsRenderer.endGlint();
    }
}
