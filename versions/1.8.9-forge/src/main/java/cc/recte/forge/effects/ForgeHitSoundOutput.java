package cc.recte.forge.effects;

import cc.recte.module.impl.effect.HitSoundOutput;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.PositionedSound;
import net.minecraft.client.audio.SoundCategory;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.BufferUtils;
import org.lwjgl.openal.AL;
import org.lwjgl.openal.AL10;
import paulscode.sound.SoundBuffer;
import paulscode.sound.codecs.CodecJOrbis;

import javax.sound.sampled.AudioFormat;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Hit Sounds' vanilla sounds through the sound handler, and imported files straight through OpenAL: decoded once
 * with the codec the game plays Ogg Vorbis with, then played as non-positioned sources at the Players volume.
 */
public final class ForgeHitSoundOutput implements HitSoundOutput {
    /** True while this output plays a vanilla sound, so the attack-sound mute lets it through. */
    public static boolean playingOwn;

    private final Map<Path, Decoded> decoded = new HashMap<Path, Decoded>();
    private final List<Integer> sources = new ArrayList<Integer>();

    @Override
    public boolean playVanilla(String name, float volume, float pitch) {
        String event = vanilla(name);
        if (event == null) {
            return false;
        }
        ISound sound = new Unpositioned(new ResourceLocation(event), volume, pitch);
        playingOwn = true;
        try {
            Minecraft.getMinecraft().getSoundHandler().playSound(sound);
        } finally {
            playingOwn = false;
        }
        return true;
    }

    /** 1.8.9 has no attack, totem or bell sounds. */
    private static String vanilla(String name) {
        switch (name) {
            case "Orb Pickup":
                return "random.orb";
            case "Level Up":
                return "random.levelup";
            case "Anvil Land":
                return "random.anvil_land";
            default:
                return null;
        }
    }

    private static float playersVolume() {
        Minecraft mc = Minecraft.getMinecraft();
        return mc.gameSettings.getSoundLevel(SoundCategory.MASTER) * mc.gameSettings.getSoundLevel(SoundCategory.PLAYERS);
    }

    /** A sound heard at full volume wherever you stand. */
    private static final class Unpositioned extends PositionedSound {
        Unpositioned(ResourceLocation sound, float volume, float pitch) {
            super(sound);
            this.volume = volume;
            this.pitch = pitch;
            this.attenuationType = ISound.AttenuationType.NONE;
        }
    }

    @Override
    public void playFile(Path file, float volume, float pitch) throws IOException {
        if (!AL.isCreated()) {
            throw new IOException("no sound device");
        }
        dropFinished();
        int buffer = buffer(file);
        AL10.alGetError();
        int source = AL10.alGenSources();
        if (AL10.alGetError() != AL10.AL_NO_ERROR) {
            throw new IOException("no free sound source");
        }
        AL10.alSourcei(source, AL10.AL_BUFFER, buffer);
        AL10.alSourcef(source, AL10.AL_GAIN, volume * playersVolume());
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
        CodecJOrbis codec = new CodecJOrbis();
        if (!codec.initialize(file.toUri().toURL())) {
            throw new IOException(file.getFileName() + " is not an Ogg Vorbis file");
        }
        SoundBuffer samples;
        try {
            samples = codec.readAll();
        } finally {
            codec.cleanup();
        }
        if (samples == null || samples.audioData == null) {
            throw new IOException(file.getFileName() + " has no sound in it");
        }
        AudioFormat format = samples.audioFormat;
        byte[] data = samples.audioData;
        if (format.isBigEndian() && format.getSampleSizeInBits() == 16) {
            for (int i = 0; i + 1 < data.length; i += 2) {
                byte swap = data[i];
                data[i] = data[i + 1];
                data[i + 1] = swap;
            }
        }
        boolean wide = format.getSampleSizeInBits() == 16;
        int alFormat = format.getChannels() == 1 ? (wide ? AL10.AL_FORMAT_MONO16 : AL10.AL_FORMAT_MONO8)
                : (wide ? AL10.AL_FORMAT_STEREO16 : AL10.AL_FORMAT_STEREO8);
        ByteBuffer direct = BufferUtils.createByteBuffer(data.length);
        direct.put(data).flip();
        AL10.alGetError();
        int buffer = AL10.alGenBuffers();
        AL10.alBufferData(buffer, alFormat, direct, (int) format.getSampleRate());
        if (AL10.alGetError() != AL10.AL_NO_ERROR) {
            AL10.alDeleteBuffers(buffer);
            throw new IOException("OpenAL did not take " + file.getFileName());
        }
        if (cached != null) {
            AL10.alDeleteBuffers(cached.buffer);
        }
        decoded.put(file, new Decoded(buffer, modified));
        return buffer;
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
        if (!AL.isCreated()) {
            sources.clear();
            decoded.clear();
            return;
        }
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

    private static final class Decoded {
        final int buffer;
        final long modified;

        Decoded(int buffer, long modified) {
            this.buffer = buffer;
            this.modified = modified;
        }
    }
}
