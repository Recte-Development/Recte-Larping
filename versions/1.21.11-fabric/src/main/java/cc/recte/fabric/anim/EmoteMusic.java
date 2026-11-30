package cc.recte.fabric.anim;

import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

import java.util.function.DoubleSupplier;

/**
 * An emote's song: it loops on the players channel, follows the Music Volume setting and is heard everywhere. A
 * fade-out plays 4 ticks at 80, 60, 40 and 20% before it stops.
 */
final class EmoteMusic extends AbstractTickableSoundInstance {
    private static final int FADE_TICKS = 4;
    private final DoubleSupplier level;
    /** Fade ticks left, or -1 while not fading. */
    private int fading = -1;

    EmoteMusic(SoundEvent sound, DoubleSupplier level) {
        super(sound, SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
        this.level = level;
        looping = true;
        relative = true;
        attenuation = Attenuation.NONE;
        volume = (float) level.getAsDouble();
    }

    void fadeOut() {
        if (fading < 0) {
            fading = FADE_TICKS;
        }
    }

    @Override
    public void tick() {
        volume = (float) Math.max(0.0, Math.min(1.0, level.getAsDouble()));
        if (fading == 0) {
            stop();
        } else if (fading > 0) {
            fading--;
            volume *= (fading + 1) / (float) (FADE_TICKS + 1);
        }
    }
}
