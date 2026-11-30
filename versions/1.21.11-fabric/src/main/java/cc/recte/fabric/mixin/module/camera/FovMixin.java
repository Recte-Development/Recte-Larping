package cc.recte.fabric.mixin.module.camera;

import cc.recte.module.impl.CustomFov;
import cc.recte.module.impl.Zoom;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Custom FOV, then Zoom. getFov answers the world's field of view when useFovSetting is true and the hand's
 * otherwise; Custom FOV sets both, Zoom narrows only the world's. Panoramic screenshots are left alone.
 */
@Mixin(GameRenderer.class)
public abstract class FovMixin {
    @Shadow
    public abstract boolean isPanoramicMode();

    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void recte$camera$fov(Camera camera, float partialTick, boolean useFovSetting,
                                  CallbackInfoReturnable<Float> cir) {
        if (isPanoramicMode()) {
            return;
        }
        float fov = CustomFov.fov(cir.getReturnValueF());
        cir.setReturnValue(useFovSetting ? Zoom.fov(fov, false) : fov);
    }
}
