package cc.recte.forge.mixin;

import cc.recte.Recte;
import cc.recte.forge.RecteForge;
import net.minecraft.client.Minecraft;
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

    @Inject(method = "shutdownMinecraftApplet", at = @At("HEAD"))
    private void recte$shutdown(CallbackInfo ci) {
        RecteForge.shutdown();
    }
}
