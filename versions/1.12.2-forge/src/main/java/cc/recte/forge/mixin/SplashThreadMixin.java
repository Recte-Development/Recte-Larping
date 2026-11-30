package cc.recte.forge.mixin;

import cc.recte.forge.LoadingScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The Runnable of Forge's splash thread. Its loop draws Forge's screen and then takes the mutex to swap buffers;
 * the loading screen is drawn over the finished frame just before that.
 */
@Mixin(targets = "net.minecraftforge.fml.client.SplashProgress$2", remap = false)
public abstract class SplashThreadMixin {
    @Inject(method = "run", at = @At(value = "INVOKE",
            target = "Ljava/util/concurrent/Semaphore;acquireUninterruptibly()V"))
    private void recte$drawLoadingScreen(CallbackInfo ci) {
        LoadingScreen.draw();
    }
}
