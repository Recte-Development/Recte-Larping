package cc.recte.fabric.mixin.module.chams;

import cc.recte.fabric.chams.CrystalViewRenderer;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Crystal View's Mute Vanilla Boom. */
@Mixin(SoundEngine.class)
public abstract class CrystalSoundMixin {
    @Inject(method = "play", at = @At("HEAD"), cancellable = true)
    private void recte$chams$muteBoom(SoundInstance sound, CallbackInfoReturnable<SoundEngine.PlayResult> cir) {
        if (CrystalViewRenderer.mutes(sound)) {
            cir.setReturnValue(SoundEngine.PlayResult.NOT_STARTED);
        }
    }
}
