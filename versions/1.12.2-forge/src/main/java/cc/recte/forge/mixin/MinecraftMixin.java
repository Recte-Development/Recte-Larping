package cc.recte.forge.mixin;

import cc.recte.Recte;
import cc.recte.forge.LoadingScreen;
import cc.recte.forge.RecteForge;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureManager;
import org.lwjgl.opengl.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Inject(method = "createDisplay", at = @At("TAIL"))
    private void recte$setWindowTitle(CallbackInfo ci) {
        Display.setTitle(Recte.NAME + " 1.12.2");
    }

    /** The window's first frame, before Forge's splash thread starts drawing. */
    @Inject(method = "createDisplay", at = @At("TAIL"))
    private void recte$showLoadingScreen(CallbackInfo ci) {
        LoadingScreen.show();
    }

    /** Vanilla's Mojang screen, drawn only when Forge's splash is disabled; the frame stays up until loading ends. */
    @Inject(method = "drawSplashScreen", at = @At("HEAD"), cancellable = true)
    private void recte$drawLoadingScreen(TextureManager textureManager, CallbackInfo ci) {
        LoadingScreen.show();
        LoadingScreen.release();
        ci.cancel();
    }

    @Inject(method = "shutdownMinecraftApplet", at = @At("HEAD"))
    private void recte$shutdown(CallbackInfo ci) {
        RecteForge.shutdown();
    }
}
