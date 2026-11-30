package cc.recte.fabric.anim;

import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

import java.util.function.DoubleSupplier;

/** An emote's song: it loops on the players channel, follows the Music Volume setting and is heard everywhere. */
final class EmoteMusic extends AbstractTickableSoundInstance {
    private final DoubleSupplier level;

    EmoteMusic(SoundEvent sound, DoubleSupplier level) {
        super(sound, SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
        this.level = level;
        looping = true;
        relative = true;
        attenuation = Attenuation.NONE;
        volume = (float) level.getAsDouble();
    }

    @Override
    public void tick() {
        volume = (float) level.getAsDouble();
    }
}
