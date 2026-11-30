package cc.recte.module.impl.lyrics;

import java.io.IOException;
import java.util.Locale;

/** Reads what a desktop player is playing. Called once per poll on the lyrics worker thread. */
interface MediaSource {
    /**
     * The song of a wanted player, preferring one that is playing; null when none has a song. Throws with a message
     * fit for the module's status line when the player cannot be read.
     */
    MediaSession read() throws IOException, InterruptedException;

    /** Ends a read in progress and frees what the source holds; may be called from another thread. */
    void close();

    /** Windows media sessions, MPRIS on Linux, or the Spotify app on macOS. */
    static MediaSource forCurrentOs(PlayerFilter players) {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (os.contains("windows")) {
            return new WindowsMediaSource(players);
        }
        if (os.contains("linux")) {
            return new LinuxMediaSource(players);
        }
        if (os.contains("mac")) {
            return new MacMediaSource(players);
        }
        return new MediaSource() {
            @Override
            public MediaSession read() throws IOException {
                throw new IOException("Lyrics read desktop players on Windows, Linux and macOS, not " + os);
            }

            @Override
            public void close() {
            }
        };
    }
}
