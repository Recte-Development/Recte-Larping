package cc.recte.forge.anim;

import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.MovingSound;
import net.minecraft.util.ResourceLocation;

import java.util.function.DoubleSupplier;

/**
 * An emote's song: it loops, follows the Music Volume setting and is heard everywhere. Its sound channel comes from
 * the resource pack's sounds.json, as on every sound of this version.
 */
final class EmoteMusic extends MovingSound {
    private final DoubleSupplier level;

    EmoteMusic(ResourceLocation sound, DoubleSupplier level) {
        super(sound);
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
