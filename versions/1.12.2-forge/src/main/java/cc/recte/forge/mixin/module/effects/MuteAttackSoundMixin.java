package cc.recte.forge.mixin.module.effects;

import cc.recte.forge.effects.ForgeHitSoundOutput;
import cc.recte.module.impl.HitSounds;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.SoundManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hit Sounds' "Mute normal hit sounds": vanilla's attack sounds stay quiet for a moment after your hits. */
@Mixin(SoundManager.class)
public abstract class MuteAttackSoundMixin {
    @Inject(method = "playSound", at = @At("HEAD"), cancellable = true)
    private void recte$effects$muteAttackSound(ISound sound, CallbackInfo ci) {
        if (!ForgeHitSoundOutput.playingOwn && HitSounds.mutesVanillaSound(sound.getSoundLocation().toString())) {
            ci.cancel();
        }
    }
}
