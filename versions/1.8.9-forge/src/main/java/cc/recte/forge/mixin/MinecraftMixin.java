package cc.recte.forge.mixin;

import cc.recte.Recte;
import cc.recte.forge.RecteForge;
import net.minecraft.client.Minecraft;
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

    @Inject(method = "shutdownMinecraftApplet", at = @At("HEAD"))
    private void recte$shutdown(CallbackInfo ci) {
        RecteForge.shutdown();
    }
}
