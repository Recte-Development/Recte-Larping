package cc.recte.module.impl.effect;

import java.io.IOException;
import java.nio.file.Path;

/** What each version plays for Hit Sounds besides the sounds bundled in sounds.json. Render thread only. */
public interface HitSoundOutput {
    /**
     * Plays the version's own sound for a Hit Sounds name such as "Attack Crit" or "Bell", at the Players volume,
     * not positioned; false if the version has no such sound.
     */
    boolean playVanilla(String name, float volume, float pitch);

    /** Decodes an Ogg Vorbis file and plays it like {@link #playVanilla}. */
    void playFile(Path file, float volume, float pitch) throws IOException;

    /** Stops and releases everything this output is playing. */
    void stop();
}
