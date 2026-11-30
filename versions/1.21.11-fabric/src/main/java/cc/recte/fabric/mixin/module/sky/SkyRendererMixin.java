package cc.recte.fabric.mixin.module.sky;

import cc.recte.fabric.sky.SkyPass;
import cc.recte.module.impl.Sky;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.SkyRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The Sky module's sky in place of the sky disc or End sky. While a world style draws, vanilla's stars, dark disc
 * and sunrise band stay hidden and its sun and moon follow their options; once a shader style has drawn this
 * frame, every vanilla celestial stays hidden.
 */
@Mixin(SkyRenderer.class)
public abstract class SkyRendererMixin {
    @Inject(method = "renderSkyDisc", at = @At("HEAD"), cancellable = true)
    private void recte$sky$replaceSkyDisc(CallbackInfo ci) {
        if (SkyPass.draw()) {
            ci.cancel();
        }
    }

    @Inject(method = "renderEndSky", at = @At("HEAD"), cancellable = true)
    private void recte$sky$replaceEndSky(CallbackInfo ci) {
        if (SkyPass.draw()) {
            ci.cancel();
        }
    }

    @Inject(method = "extractRenderState", at = @At("RETURN"))
    private void recte$sky$hideStars(ClientLevel level, float partialTick, Camera camera, SkyRenderState state,
                                     CallbackInfo ci) {
        if (SkyPass.activeWorld() != null) {
            state.starBrightness = 0;
        }
    }

    @Inject(method = "renderSunMoonAndStars", at = @At("HEAD"), cancellable = true)
    private void recte$sky$hideCelestials(CallbackInfo ci) {
        if (SkyPass.shaderDrawn()) {
            ci.cancel();
        }
    }

    @Inject(method = "renderSun", at = @At("HEAD"), cancellable = true)
    private void recte$sky$hideSun(CallbackInfo ci) {
        Sky sky = SkyPass.activeWorld();
        if (sky != null && !sky.showsVanillaSun()) {
            ci.cancel();
        }
    }

    @Inject(method = "renderMoon", at = @At("HEAD"), cancellable = true)
    private void recte$sky$hideMoon(CallbackInfo ci) {
        Sky sky = SkyPass.activeWorld();
        if (sky != null && !sky.showsVanillaMoon()) {
            ci.cancel();
        }
    }

    @Inject(method = {"renderDarkDisc", "renderSunriseAndSunset"}, at = @At("HEAD"), cancellable = true)
    private void recte$sky$hideHorizonLayers(CallbackInfo ci) {
        if (SkyPass.activeWorld() != null || SkyPass.shaderDrawn()) {
            ci.cancel();
        }
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void recte$sky$release(CallbackInfo ci) {
        SkyPass.close();
    }
}
