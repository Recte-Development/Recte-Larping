package cc.recte.fabric.mixin.module.lyrics;

import cc.recte.fabric.lyrics.LyricsRenderer;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class LyricsBootstrapMixin {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void recte$lyrics$register(CallbackInfo ci) {
        LyricsRenderer.register();
    }
}
