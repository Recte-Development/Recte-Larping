package cc.recte.forge.anim;

import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.MovingSound;
import net.minecraft.util.ResourceLocation;

import java.util.function.DoubleSupplier;

/**
 * An emote's song: it loops, follows the Music Volume setting and is heard everywhere. Its sound channel comes from
 * the resource pack's sounds.json, as on every sound of this version. A fade-out plays 4 ticks at 80, 60, 40 and 20%
 * before it stops.
 */
final class EmoteMusic extends MovingSound {
    private static final int FADE_TICKS = 4;
    private final DoubleSupplier level;
    /** Fade ticks left, or -1 while not fading. */
    private int fading = -1;

    EmoteMusic(ResourceLocation sound, DoubleSupplier level) {
        super(sound);
        this.level = level;
        repeat = true;
        repeatDelay = 0;
        attenuationType = ISound.AttenuationType.NONE;
        volume = (float) level.getAsDouble();
    }

    void fadeOut() {
        if (fading < 0) {
            fading = FADE_TICKS;
        }
    }

    @Override
    public void update() {
        volume = (float) Math.max(0.0, Math.min(1.0, level.getAsDouble()));
        if (fading == 0) {
            donePlaying = true;
        } else if (fading > 0) {
            fading--;
            volume *= (fading + 1) / (float) (FADE_TICKS + 1);
        }
    }
}
