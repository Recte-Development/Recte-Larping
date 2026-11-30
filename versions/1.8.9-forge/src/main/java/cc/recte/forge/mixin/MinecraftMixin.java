package cc.recte.forge.mixin;

import cc.recte.Recte;
import cc.recte.forge.LoadingScreen;
import cc.recte.forge.RecteForge;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.resources.DefaultResourcePack;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.FileNotFoundException;
import java.io.InputStream;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Inject(method = "createDisplay", at = @At("TAIL"))
    private void recte$setWindowTitle(CallbackInfo ci) {
        Display.setTitle(Recte.NAME + " 1.8.9");
    }

    /** The window's first frame, before Forge's splash thread starts drawing. */
    @Inject(method = "createDisplay", at = @At("TAIL"))
    private void recte$showLoadingScreen(CallbackInfo ci) {
        LoadingScreen.show();
    }

    /** Answers vanilla's requests for {@code icons/icon_16x16.png} and {@code icon_32x32.png} from Recte's assets. */
    @Redirect(method = "setWindowIcon", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/resources/DefaultResourcePack;getInputStreamAssets(Lnet/minecraft/util/ResourceLocation;)Ljava/io/InputStream;"))
    private InputStream recte$openWindowIcon(DefaultResourcePack pack, ResourceLocation location)
            throws FileNotFoundException {
        String path = "/assets/" + Recte.MOD_ID + "/" + location.getResourcePath();
        InputStream in = Recte.class.getResourceAsStream(path);
        if (in == null) {
            throw new FileNotFoundException(path);
        }
        return in;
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
