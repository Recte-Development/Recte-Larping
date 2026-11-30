package cc.recte.forge.mixin;

import cc.recte.forge.LoadingScreen;
import net.minecraftforge.fml.client.SplashProgress;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SplashProgress.class, remap = false)
public abstract class SplashProgressMixin {
    /** By the end of finish the splash thread has stopped and the client thread holds the window's context again. */
    @Inject(method = "finish", at = @At("TAIL"))
    private static void recte$releaseLoadingScreen(CallbackInfo ci) {
        LoadingScreen.release();
    }
}
