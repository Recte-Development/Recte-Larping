package cc.recte.module.impl.cosmetic;

import cc.recte.Recte;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

/**
 * A model or texture Recte may not redistribute. The user copies it from the reference's asset folder into
 * {@code config/recte/imported/}, keeping its path under that folder. Presence is checked again at most every
 * {@link #RECHECK_NANOS}, so an import shows up without a restart.
 */
public final class ImportedFile {
    static final long RECHECK_NANOS = TimeUnit.SECONDS.toNanos(2);

    private final String path;
    private final Clock clock;
    private Path root;
    private boolean checked;
    private boolean present;
    private long checkedAt;

    /** A path under the imported folder, with forward slashes, such as "models/hats/horns.bin". */
    public ImportedFile(String path) {
        this(null, path, new Clock());
    }

    ImportedFile(Path root, String path, Clock clock) {
        this.root = root;
        this.path = path;
        this.clock = clock;
    }

    /** Where the file goes, relative to the game folder, as status lines name it. */
    public String location() {
        return "config/recte/imported/" + path;
    }

    public boolean isPresent() {
        long now = clock.nanoTime();
        if (!checked || now - checkedAt >= RECHECK_NANOS) {
            present = Files.isRegularFile(file());
            checked = true;
            checkedAt = now;
        }
        return present;
    }

    public byte[] read() throws IOException {
        return Files.readAllBytes(file());
    }

    private Path file() {
        if (root == null) {
            root = Recte.platform().configDir().resolve("imported");
        }
        return root.resolve(path);
    }

    static class Clock {
        long nanoTime() {
            return System.nanoTime();
        }
    }
}
