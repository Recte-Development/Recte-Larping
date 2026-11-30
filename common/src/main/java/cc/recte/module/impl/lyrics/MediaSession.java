package cc.recte.module.impl.lyrics;

/**
 * What a desktop player reported about its song. Times are seconds; {@link #observedAt} is the
 * {@link System#nanoTime} at which the position was read. Immutable.
 */
public final class MediaSession {
    /** How far {@link #positionAt} runs the position on past the last report, in case the player stops reporting. */
    private static final double MAX_EXTRAPOLATION_SECONDS = 3;

    private final String id;
    private final String title;
    private final String artist;
    private final String album;
    private final double duration;
    private final double position;
    private final boolean playing;
    private final long observedAt;

    /** A duration of 0 means the player did not report one. */
    public MediaSession(String id, String title, String artist, String album, double duration, double position,
                        boolean playing, long observedAt) {
        checkText("id", id, 1024);
        checkText("title", title, 512);
        checkText("artist", artist, 512);
        checkText("album", album, 512);
        checkTime("duration", duration);
        checkTime("position", position);
        this.id = id;
        this.title = title;
        this.artist = artist;
        this.album = album;
        this.duration = duration;
        this.position = position;
        this.playing = playing;
        this.observedAt = observedAt;
    }

    private static void checkText(String field, String value, int maxLength) {
        if (value == null) {
            throw new IllegalArgumentException("Media session " + field + " is missing");
        }
        if (value.length() > maxLength) {
            throw new IllegalArgumentException("Media session " + field + " has " + value.length()
                    + " characters, more than " + maxLength);
        }
    }

    private static void checkTime(String field, double seconds) {
        if (Double.isNaN(seconds) || Double.isInfinite(seconds) || seconds < 0) {
            throw new IllegalArgumentException("Media session " + field + " " + seconds + " is not a time");
        }
    }

    /** The same session with another title and artist. */
    MediaSession withSong(String title, String artist) {
        return new MediaSession(id, title, artist, album, duration, position, playing, observedAt);
    }

    /** The player's own track id; may be empty. */
    public String id() {
        return id;
    }

    public String title() {
        return title;
    }

    public String artist() {
        return artist;
    }

    /** May be empty. */
    public String album() {
        return album;
    }

    public double duration() {
        return duration;
    }

    public boolean isPlaying() {
        return playing;
    }

    public long observedAt() {
        return observedAt;
    }

    /** Identifies the song for the lyrics cache, whichever player plays it. */
    public String key() {
        return title + '\u001f' + artist + '\u001f' + album + '\u001f' + Math.round(duration);
    }

    /** The playback position at a {@link System#nanoTime}, run on from the report while playing. */
    public double positionAt(long nanos) {
        double elapsed = playing
                ? Math.max(0, Math.min(MAX_EXTRAPOLATION_SECONDS, (nanos - observedAt) / 1e9))
                : 0;
        return duration > 0 ? Math.min(duration, position + elapsed) : position + elapsed;
    }
}
