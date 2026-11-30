package cc.recte.forge.mixin.module.camera;

import cc.recte.module.impl.CustomFov;
import cc.recte.module.impl.Zoom;
import net.minecraft.client.renderer.EntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Custom FOV, then Zoom. getFOVModifier answers the world's field of view when useFOVSetting is true and the hand's
 * otherwise; Custom FOV sets both, Zoom narrows only the world's. The debug view renders a panorama: left alone.
 */
@Mixin(EntityRenderer.class)
public abstract class FovMixin {
    @Shadow
    private boolean debugView;

    @Inject(method = "getFOVModifier", at = @At("RETURN"), cancellable = true)
    private void recte$camera$fov(float partialTicks, boolean useFOVSetting, CallbackInfoReturnable<Float> cir) {
        if (debugView) {
            return;
        }
        float fov = CustomFov.fov(cir.getReturnValue());
        cir.setReturnValue(useFOVSetting ? Zoom.fov(fov, false) : fov);
    }
}
