package cc.recte.module.impl;

import cc.recte.module.impl.effect.HitSoundOutput;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** The tests' sound output: records what would play, as "name at volume". */
public final class RecordingHitSoundOutput implements HitSoundOutput {
    static final List<String> PLAYED = new ArrayList<String>();

    @Override
    public boolean playVanilla(String name, float volume, float pitch) {
        PLAYED.add(name + " at " + volume);
        return true;
    }

    @Override
    public void playFile(Path file, float volume, float pitch) {
        PLAYED.add(file.getFileName() + " at " + volume);
    }

    @Override
    public void stop() {
    }
}
