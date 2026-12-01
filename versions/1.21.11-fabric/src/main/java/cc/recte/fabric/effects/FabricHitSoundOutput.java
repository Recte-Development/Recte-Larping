package cc.recte.fabric.effects;

import cc.recte.module.impl.effect.HitSoundOutput;
import com.mojang.blaze3d.audio.SoundBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.JOrbisAudioStream;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import org.lwjgl.openal.AL10;

import javax.sound.sampled.AudioFormat;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;

/**
 * Hit Sounds' vanilla sounds through the sound manager, and imported files straight through OpenAL: decoded once
 * with the game's Ogg decoder, then played as non-positioned sources at the Players volume.
 */
public final class FabricHitSoundOutput implements HitSoundOutput {
    /** True while this output plays a vanilla sound, so the attack-sound mute lets it through. */
    public static boolean playingOwn;

    private final Map<Path, Decoded> decoded = new HashMap<>();
    private final List<Integer> sources = new ArrayList<>();

    @Override
    public boolean playVanilla(String name, float volume, float pitch) {
        SoundEvent event = switch (name) {
            case "Attack Crit" -> SoundEvents.PLAYER_ATTACK_CRIT;
            case "Attack Strong" -> SoundEvents.PLAYER_ATTACK_STRONG;
            case "Attack Weak" -> SoundEvents.PLAYER_ATTACK_WEAK;
            case "Attack Sweep" -> SoundEvents.PLAYER_ATTACK_SWEEP;
            case "Attack Knockback" -> SoundEvents.PLAYER_ATTACK_KNOCKBACK;
            case "Orb Pickup" -> SoundEvents.EXPERIENCE_ORB_PICKUP;
            case "Level Up" -> SoundEvents.PLAYER_LEVELUP;
            case "Totem Use" -> SoundEvents.TOTEM_USE;
            case "Anvil Land" -> SoundEvents.ANVIL_LAND;
            case "Bell" -> SoundEvents.BELL_BLOCK;
            default -> null;
        };
        if (event == null) {
            return false;
        }
        SimpleSoundInstance sound = new SimpleSoundInstance(event.location(), SoundSource.PLAYERS, volume, pitch,
                SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true);
        playingOwn = true;
        try {
            Minecraft.getInstance().getSoundManager().play(sound);
        } finally {
            playingOwn = false;
        }
        return true;
    }

    @Override
    public void playFile(Path file, float volume, float pitch) throws IOException {
        dropFinished();
        int buffer = buffer(file);
        AL10.alGetError();
        int source = AL10.alGenSources();
        if (AL10.alGetError() != AL10.AL_NO_ERROR) {
            throw new IOException("no sound device");
        }
        float players = Minecraft.getInstance().options.getFinalSoundSourceVolume(SoundSource.PLAYERS);
        AL10.alSourcei(source, AL10.AL_BUFFER, buffer);
        AL10.alSourcef(source, AL10.AL_GAIN, volume * players);
        AL10.alSourcef(source, AL10.AL_PITCH, pitch);
        AL10.alSourcei(source, AL10.AL_SOURCE_RELATIVE, AL10.AL_TRUE);
        AL10.alSource3f(source, AL10.AL_POSITION, 0, 0, 0);
        AL10.alSourcePlay(source);
        sources.add(source);
    }

    /** The file's OpenAL buffer, decoded again only when the file changed. */
    private int buffer(Path file) throws IOException {
        long modified = Files.getLastModifiedTime(file).toMillis();
        Decoded cached = decoded.get(file);
        if (cached != null && cached.modified == modified) {
            return cached.buffer;
        }
        ByteBuffer samples;
        AudioFormat format;
        try (InputStream in = Files.newInputStream(file); JOrbisAudioStream stream = new JOrbisAudioStream(in)) {
            samples = stream.readAll();
            format = stream.getFormat();
        }
        OptionalInt buffer = new SoundBuffer(samples, format).releaseAlBuffer();
        if (buffer.isEmpty()) {
            throw new IOException("OpenAL did not take " + file.getFileName());
        }
        if (cached != null) {
            AL10.alDeleteBuffers(cached.buffer);
        }
        decoded.put(file, new Decoded(buffer.getAsInt(), modified));
        return buffer.getAsInt();
    }

    private void dropFinished() {
        for (Iterator<Integer> it = sources.iterator(); it.hasNext(); ) {
            int source = it.next();
            if (AL10.alGetSourcei(source, AL10.AL_SOURCE_STATE) == AL10.AL_STOPPED) {
                AL10.alDeleteSources(source);
                it.remove();
            }
        }
    }

    @Override
    public void stop() {
        for (int source : sources) {
            AL10.alSourceStop(source);
            AL10.alDeleteSources(source);
        }
        sources.clear();
        for (Decoded cached : decoded.values()) {
            AL10.alDeleteBuffers(cached.buffer);
        }
        decoded.clear();
    }

    private record Decoded(int buffer, long modified) {
    }
}
