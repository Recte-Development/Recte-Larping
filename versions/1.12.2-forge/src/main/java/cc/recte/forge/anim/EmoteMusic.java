package cc.recte.forge.anim;

import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.MovingSound;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;

import java.util.function.DoubleSupplier;

/** An emote's song: it loops on the players channel, follows the Music Volume setting and is heard everywhere. */
final class EmoteMusic extends MovingSound {
    private final DoubleSupplier level;

    EmoteMusic(SoundEvent sound, DoubleSupplier level) {
        super(sound, SoundCategory.PLAYERS);
        this.level = level;
        repeat = true;
        repeatDelay = 0;
        attenuationType = ISound.AttenuationType.NONE;
        volume = (float) level.getAsDouble();
    }

    @Override
    public void update() {
        volume = (float) level.getAsDouble();
    }
}
