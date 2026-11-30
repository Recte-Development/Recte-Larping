package cc.recte.forge.platform;

import cc.recte.Recte;
import cc.recte.platform.Sounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.PositionedSound;
import net.minecraft.util.ResourceLocation;

/**
 * Plays the events of {@code assets/recte/sounds.json}; the game warns in its log about events it does not know.
 * 1.8.9 takes the volume slider from each event's "category" there, so the channel is not used.
 */
final class ForgeSounds implements Sounds {
    private final Minecraft minecraft;

    ForgeSounds(Minecraft minecraft) {
        this.minecraft = minecraft;
    }

    @Override
    public void play(String event, Channel channel, float volume, float pitch) {
        minecraft.getSoundHandler().playSound(new ListenerSound(new ResourceLocation(Recte.MOD_ID, event), volume,
                pitch));
    }

    /** Heard where the listener is, like the GUI's button click, at any volume; the game clamps the pitch. */
    private static final class ListenerSound extends PositionedSound {
        ListenerSound(ResourceLocation event, float volume, float pitch) {
            super(event);
            this.volume = volume;
            this.pitch = pitch;
            attenuationType = ISound.AttenuationType.NONE;
        }
    }
}
