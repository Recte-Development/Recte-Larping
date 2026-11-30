package cc.recte.module.impl.lyrics;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LyricLinesTest {
    private static final long SECOND = 1_000_000_000L;
    private static final LyricsResult SYNCED = LyricsResult.synced(
            TimedLyrics.parse("[00:10.00]<00:10.00>First <00:11.00>line\n[00:14.00]Second line\n[00:20.00]"));

    @Test
    void theLineBeingSungIsShown() {
        LyricLines lines = new LyricLines();

        assertTrue(lines.update(snapshot(12, SYNCED), 0, false, 0));
        assertEquals(Collections.singletonList("First line"), lines.lines());
        assertFalse(lines.update(snapshot(12.5, SYNCED), 0, false, 0));
        assertTrue(lines.update(snapshot(14, SYNCED), 0, false, 0));
        assertEquals(Collections.singletonList("Second line"), lines.lines());
    }

    @Test
    void anEmptyCueClearsTheLine() {
        LyricLines lines = new LyricLines();
        lines.update(snapshot(15, SYNCED), 0, false, 0);

        assertTrue(lines.update(snapshot(21, SYNCED), 0, false, 0));
        assertEquals(Collections.emptyList(), lines.lines());
    }

    @Test
    void withWordsTheWordBeingSungIsShown() {
        LyricLines lines = new LyricLines();

        lines.update(snapshot(10.5, SYNCED), 0, true, 0);
        assertEquals(Collections.singletonList("First"), lines.lines());
        int firstWord = lines.revision();
        lines.update(snapshot(11.2, SYNCED), 0, true, 0);
        assertEquals(Collections.singletonList("line"), lines.lines());
        assertEquals(firstWord + 1, lines.revision());
    }

    @Test
    void theTimingOffsetShowsLyricsEarlier() {
        LyricLines lines = new LyricLines();

        lines.update(snapshot(13.5, SYNCED), 0, false, 0.5);

        assertEquals(Collections.singletonList("Second line"), lines.lines());
    }

    @Test
    void untimedLyricsShowTheirFirstLine() {
        LyricLines lines = new LyricLines();

        lines.update(snapshot(100, LyricsResult.untimed(Arrays.asList("Only line", "Another"))), 0, false, 0);

        assertEquals(Collections.singletonList("Only line"), lines.lines());
    }

    @Test
    void aPlayerThatStoppedReportingShowsNothing() {
        LyricLines lines = new LyricLines();

        lines.update(snapshot(12, SYNCED), 5 * SECOND, false, 0);

        assertEquals(Collections.emptyList(), lines.lines());
    }

    @Test
    void jumpsInThePositionCountAsSeeks() {
        LyricLines lines = new LyricLines();
        lines.update(snapshot(10.2, SYNCED), 0, false, 0);

        lines.update(snapshot(10.9, SYNCED), 0, false, 0);
        assertFalse(lines.seeked());
        lines.update(snapshot(14.5, SYNCED), 0, false, 0);
        assertTrue(lines.seeked());
    }

    /** A paused song at the position, so the position does not run on between frames. */
    private static LyricsService.Snapshot snapshot(double position, LyricsResult lyrics) {
        return new LyricsService.Snapshot(new MediaSession("", "Song", "Artist", "", 60, position, false, 0), lyrics, "");
    }
}
