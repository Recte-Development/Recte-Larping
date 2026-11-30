package cc.recte.fabric.mixin.module.guiworld;

import cc.recte.module.impl.GuiAnimation;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * GUI Animation's Camera Zoom smooths the world's field of view. A lower priority than the default applies it
 * first, so Custom FOV and Zoom, as in the reference, change the smoothed value rather than being smoothed.
 */
@Mixin(value = GameRenderer.class, priority = 900)
public abstract class GameRendererFovMixin {
    @Shadow
    public abstract boolean isPanoramicMode();

    @ModifyReturnValue(method = "getFov", at = @At("RETURN"))
    private float recte$guiworld$smoothFov(float fov, Camera camera, float partialTick, boolean useFovSetting) {
        GuiAnimation animation = GuiAnimation.active();
        if (animation == null || !useFovSetting || isPanoramicMode()) {
            return fov;
        }
        return animation.smoothFov(fov, System.nanoTime());
    }
}
