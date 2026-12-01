package cc.recte.fabric.mixin.module.effects;

import cc.recte.fabric.effects.FabricHitSoundOutput;
import cc.recte.module.impl.HitSounds;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hit Sounds' "Mute normal hit sounds": vanilla's attack sounds stay quiet for a moment after your hits. */
@Mixin(SoundEngine.class)
public abstract class MuteAttackSoundMixin {
    @Inject(method = "play", at = @At("HEAD"), cancellable = true)
    private void recte$effects$muteAttackSound(SoundInstance sound, CallbackInfoReturnable<SoundEngine.PlayResult> cir) {
        if (!FabricHitSoundOutput.playingOwn && HitSounds.mutesVanillaSound(sound.getIdentifier().toString())) {
            cir.setReturnValue(SoundEngine.PlayResult.NOT_STARTED);
        }
    }
}
