package cc.recte.module.impl.lyrics;

import java.util.Collections;
import java.util.List;

/**
 * What lrclib.net had for a song: time-synced lyrics, lines without timing, or neither, with a status line for
 * the module and how long to keep the answer before asking again. Immutable.
 */
public final class LyricsResult {
    static final LyricsResult INSTRUMENTAL = new LyricsResult(null, Collections.<String>emptyList(),
            "Instrumental track", 600, false);
    static final LyricsResult NOT_FOUND = new LyricsResult(null, Collections.<String>emptyList(),
            "No lyrics found for this song", 600, false);

    private final TimedLyrics timed;
    private final List<String> plain;
    private final String status;
    private final long retryAfterSeconds;
    private final boolean throttled;

    LyricsResult(TimedLyrics timed, List<String> plain, String status, long retryAfterSeconds, boolean throttled) {
        this.timed = timed;
        this.plain = Collections.unmodifiableList(plain);
        this.status = status;
        this.retryAfterSeconds = retryAfterSeconds;
        this.throttled = throttled;
    }

    static LyricsResult synced(TimedLyrics timed) {
        return new LyricsResult(timed, Collections.<String>emptyList(), "Synced lyrics", 0, false);
    }

    static LyricsResult untimed(List<String> lines) {
        return new LyricsResult(null, lines, "Lyrics available without timing", 0, false);
    }

    /** The provider asked to slow down (HTTP 429 or 503): no lookups at all until the retry time. */
    static LyricsResult throttled(String status, long retryAfterSeconds) {
        return new LyricsResult(null, Collections.<String>emptyList(), status, retryAfterSeconds, true);
    }

    static LyricsResult failed(String status, long retryAfterSeconds) {
        return new LyricsResult(null, Collections.<String>emptyList(), status, retryAfterSeconds, false);
    }

    /** Null without time-synced lyrics. */
    public TimedLyrics timed() {
        return timed;
    }

    /** The lines without timing, when only those exist. */
    public List<String> plain() {
        return plain;
    }

    public String status() {
        return status;
    }

    /** 0 to keep the answer until newer songs push it out of the cache. */
    long retryAfterSeconds() {
        return retryAfterSeconds;
    }

    boolean isThrottled() {
        return throttled;
    }
}
