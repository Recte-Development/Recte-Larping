package cc.recte.forge.mixin;

import cc.recte.forge.LoadingScreen;
import net.minecraftforge.fml.client.SplashProgress;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SplashProgress.class, remap = false)
public abstract class SplashProgressMixin {
    /** Loading is over once finish runs; this is just before it tells the splash thread to stop. */
    @Inject(method = "finish", at = @At(value = "FIELD", target = "Lnet/minecraftforge/fml/client/SplashProgress;done:Z",
            opcode = Opcodes.PUTSTATIC))
    private static void recte$showLoadingComplete(CallbackInfo ci) {
        LoadingScreen.complete();
    }

    /** By the end of finish the splash thread has stopped and the client thread holds the window's context again. */
    @Inject(method = "finish", at = @At("TAIL"))
    private static void recte$releaseLoadingScreen(CallbackInfo ci) {
        LoadingScreen.release();
    }
}
