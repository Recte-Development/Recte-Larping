package cc.recte.forge.mixin.module.chams;

import cc.recte.forge.chams.CrystalViewRenderer;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.SoundHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Crystal View's Mute Vanilla Boom. */
@Mixin(SoundHandler.class)
public abstract class CrystalSoundMixin {
    @Inject(method = "playSound", at = @At("HEAD"), cancellable = true)
    private void recte$chams$muteBoom(ISound sound, CallbackInfo ci) {
        if (CrystalViewRenderer.mutes(sound)) {
            ci.cancel();
        }
    }
}
