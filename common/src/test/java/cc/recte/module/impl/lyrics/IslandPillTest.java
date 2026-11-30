package cc.recte.module.impl.lyrics;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class IslandPillTest {
    private static final LyricsResult SYNCED = LyricsResult.synced(
            TimedLyrics.parse("[00:10.00]<00:10.00>Paper <00:10.80>lanterns <00:11.60>rise\n[00:20.00]Next"));

    @Test
    void nothingPlayingLeavesThePillIdle() {
        assertSame(IslandPill.Line.IDLE, IslandPill.line(null, 0, style(IslandPill.Display.LINE, true)));
        assertSame(IslandPill.Line.IDLE, IslandPill.line(new LyricsService.Snapshot(null, null, "Play a song"), 0,
                style(IslandPill.Display.LINE, true)));
    }

    @Test
    void betweenLyricsThePillShowsTheSongIfAsked() {
        LyricsService.Snapshot snapshot = snapshot(5, true, SYNCED);

        IslandPill.Line line = IslandPill.line(snapshot, 0, style(IslandPill.Display.LINE, true));

        assertEquals(IslandPill.Kind.SONG, line.kind);
        assertEquals("Paper Lanterns  \u00b7  The Example Band", line.text);
        assertSame(IslandPill.Line.IDLE, IslandPill.line(snapshot, 0, style(IslandPill.Display.LINE, false)));
    }

    @Test
    void aPausedSongShowsItsTitleNotItsLyric() {
        IslandPill.Line line = IslandPill.line(snapshot(10.5, false, SYNCED), 0, style(IslandPill.Display.LINE, true));

        assertEquals(IslandPill.Kind.SONG, line.kind);
        assertFalse(line.playing);
    }

    @Test
    void lineModeShowsTheWholeLineAndHowFarThroughItTheSongIs() {
        IslandPill.Line line = IslandPill.line(snapshot(12.5, true, SYNCED), 0, style(IslandPill.Display.LINE, true));

        assertEquals(IslandPill.Kind.LYRIC, line.kind);
        assertEquals("Paper lanterns rise", line.text);
        assertEquals(0.25, line.progress, 1e-9);
    }

    @Test
    void karaokeLightsTheWordsSungSoFar() {
        IslandPill.Line line = IslandPill.line(snapshot(10.9, true, SYNCED), 0, style(IslandPill.Display.KARAOKE, true));

        assertEquals(Arrays.asList("Paper", "lanterns", "rise"), line.words);
        assertEquals(1, line.sung);
        assertEquals("Paper lanterns rise", line.measure);
    }

    @Test
    void wordModeShowsOneWordAndSizesThePillForTheLongest() {
        IslandPill.Style words = style(IslandPill.Display.WORD, true);

        IslandPill.Line first = IslandPill.line(snapshot(11.7, true, SYNCED), 0, words);
        IslandPill.Line second = IslandPill.line(snapshot(11.9, true, SYNCED), 0, words);

        assertEquals("rise", first.text);
        assertEquals(first.key, second.key);
        assertNotEquals(IslandPill.line(snapshot(10.1, true, SYNCED), 0, words).key, first.key);
        assertEquals(null, first.measure);
    }

    @Test
    void theTimingOffsetShowsLyricsEarlier() {
        IslandPill.Style early = new IslandPill.Style(IslandPill.Display.LINE, 1, true, true, true, 0xFFECECEC);

        assertEquals("Next", IslandPill.line(snapshot(19.2, true, SYNCED), 0, early).text);
    }

    private static IslandPill.Style style(IslandPill.Display display, boolean song) {
        return new IslandPill.Style(display, 0, song, true, true, 0xFFECECEC);
    }

    /** A song at the position, observed at time 0. */
    private static LyricsService.Snapshot snapshot(double position, boolean playing, LyricsResult lyrics) {
        return new LyricsService.Snapshot(new MediaSession("", "Paper Lanterns", "The Example Band", "", 200, position,
                playing, 0), lyrics, "");
    }
}
