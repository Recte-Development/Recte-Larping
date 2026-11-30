package cc.recte.forge.platform;

import cc.recte.Recte;
import cc.recte.platform.Sounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;

final class ForgeSounds implements Sounds {
    private final Minecraft minecraft;

    ForgeSounds(Minecraft minecraft) {
        this.minecraft = minecraft;
    }

    /** Heard where the listener is, as the GUI's button click; 1.12.2 has no Interface slider, so the UI uses Master. */
    @Override
    public void play(String event, Channel channel, float volume, float pitch) {
        SoundCategory category = channel == Channel.PLAYERS ? SoundCategory.PLAYERS : SoundCategory.MASTER;
        minecraft.getSoundHandler().playSound(new PositionedSoundRecord(new ResourceLocation(Recte.MOD_ID, event),
                category, volume, pitch, false, 0, ISound.AttenuationType.NONE, 0, 0, 0));
    }
}
