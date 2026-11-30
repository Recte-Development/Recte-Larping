package cc.recte.module.impl.lyrics;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Chooses what the world shows for each worker snapshot: the current lyric line, or with words the word being sung,
 * or the first line of untimed lyrics; and notices when playback jumped.
 */
public final class LyricLines {
    /** A snapshot older than this means the worker stopped hearing from the player. */
    static final long STALE_NANOS = TimeUnit.SECONDS.toNanos(4);
    /** Positions further apart than this between frames count as a seek. */
    private static final double SEEK_SECONDS = 1.25;
    private static final int MAX_WORD_INDEX = 255;

    private List<String> lines = Collections.emptyList();
    private String trackKey = "";
    private String text = "";
    private LyricsResult lyrics;
    private MediaSession playback;
    private String playbackKey = "";
    private int lineIndex = -1;
    private int wordIndex = -1;
    private boolean words;
    private double lastPosition;
    private boolean seeked;

    /**
     * Takes the snapshot at a {@link System#nanoTime}; true if what is shown changed. {@code offsetSeconds} is the
     * Timing Offset setting: positive shows lyrics earlier.
     */
    public boolean update(LyricsService.Snapshot snapshot, long nanos, boolean words, double offsetSeconds) {
        MediaSession session = snapshot.playback();
        LyricsResult result = snapshot.lyrics();
        if (session != playback) {
            playback = session;
            playbackKey = session == null ? "" : session.key();
        }
        boolean fresh = session != null && nanos - session.observedAt() <= STALE_NANOS;
        String key = fresh ? playbackKey : "";
        double position = session == null ? 0 : Math.max(0, session.positionAt(nanos) + offsetSeconds);
        int line = -1;
        int word = -1;
        String current = "";
        if (!key.isEmpty() && result != null && result.timed() != null) {
            TimedLyrics timed = result.timed();
            line = timed.cueAt(position);
            current = timed.textAt(line, position);
            if (line >= 0 && words && !Strings.isBlank(current)) {
                TimedLyrics.Cue cue = timed.cues().get(line);
                double next = line + 1 < timed.cues().size() ? timed.cues().get(line + 1).seconds()
                        : session.duration();
                double lineSeconds = Math.max(0.2, Math.min(TimedLyrics.MAX_LINE_SECONDS, next - cue.seconds()));
                List<TimedLyrics.Word> sung = cue.words(cue.seconds() + lineSeconds);
                word = Math.min(TimedLyrics.wordAt(sung, position), MAX_WORD_INDEX);
                if (word >= 0) {
                    current = sung.get(word).text();
                }
            }
        }
        boolean sameTrack = trackKey.equals(key) && lyrics == result && this.words == words;
        seeked = !(sameTrack && line >= lineIndex && line <= lineIndex + 1
                && Math.abs(position - lastPosition) <= SEEK_SECONDS);
        lastPosition = position;
        if (sameTrack && lineIndex == line && wordIndex == word && text.equals(current)) {
            return false;
        }
        trackKey = key;
        lyrics = result;
        lineIndex = line;
        wordIndex = word;
        text = current;
        this.words = words;
        if (key.isEmpty() || result == null) {
            lines = Collections.emptyList();
        } else if (result.timed() == null) {
            lines = firstNonBlank(result.plain());
        } else {
            lines = Strings.isBlank(current) ? Collections.<String>emptyList() : Collections.singletonList(current);
        }
        return true;
    }

    /** True if the last update jumped: a new song or lyrics, a mode change, or a seek. */
    public boolean seeked() {
        return seeked;
    }

    /** What to show: empty, or one line (or word). */
    public List<String> lines() {
        return lines;
    }

    /** Changes with every new line and, with words, every new word, also when the text repeats. */
    public int revision() {
        return wordIndex < 0 ? lineIndex : lineIndex * (MAX_WORD_INDEX + 1) + wordIndex;
    }

    private static List<String> firstNonBlank(List<String> plain) {
        for (String line : plain) {
            if (!Strings.isBlank(line)) {
                return Collections.singletonList(line);
            }
        }
        return Collections.emptyList();
    }

    public void reset() {
        lines = Collections.emptyList();
        trackKey = "";
        text = "";
        lyrics = null;
        playback = null;
        playbackKey = "";
        lineIndex = -1;
        wordIndex = -1;
        words = false;
        lastPosition = 0;
        seeked = false;
    }
}
