package cc.recte.module.impl.lyrics;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What each platform's player reports, turned into sessions. */
class MediaSourceParsingTest {
    private static final double EPSILON = 1e-9;
    private static final long TICKS_PER_SECOND = 10_000_000L;
    private static final long SECONDS_FROM_1601_TO_1970 = 11644473600L;

    @Test
    void windowsTimelinesRunOnFromTheirLastUpdateWhilePlaying() {
        long now = 1_800_000_000_000L;
        long updated = (now / 1000 - 2 + SECONDS_FROM_1601_TO_1970) * TICKS_PER_SECOND;

        MediaSession playing = WindowsMediaSource.trackState("Spotify.exe", "Song", "Artist", "Album",
                200 * TICKS_PER_SECOND, 10 * TICKS_PER_SECOND, updated, true, now, 7);
        MediaSession paused = WindowsMediaSource.trackState("Spotify.exe", "Song", "Artist", "Album",
                200 * TICKS_PER_SECOND, 10 * TICKS_PER_SECOND, updated, false, now, 7);

        assertEquals(200, playing.duration(), EPSILON);
        assertEquals(12, playing.positionAt(7), EPSILON);
        assertEquals(10, paused.positionAt(7), EPSILON);
        assertEquals(7, playing.observedAt());
    }

    @Test
    void windowsSessionsWithoutATitleOrArtistAreSkipped() {
        assertNull(WindowsMediaSource.trackState("MSEdge", "Some page", " ", "", 0, 0, 0, true, 0, 0));
        assertNull(WindowsMediaSource.trackState("MSEdge", "", "Artist", "", 0, 0, 0, true, 0, 0));
    }

    @Test
    void windowsPositionsStayWithinTheSong() {
        MediaSession session = WindowsMediaSource.trackState("Spotify.exe", "Song", "Artist", "", 100 * TICKS_PER_SECOND,
                150 * TICKS_PER_SECOND, 0, false, 0, 0);

        assertEquals(100, session.positionAt(0), EPSILON);
    }

    @Test
    void spotifyOnMacReportsSevenFields() throws IOException {
        MediaSession session = MacMediaSource.parse(
                "playing\u001fspotify:track:1\u001f Song \u001fArtist\u001fAlbum\u001f200000\u001f15000", 3);

        assertEquals("Song", session.title());
        assertEquals("spotify:track:1", session.id());
        assertEquals(200, session.duration(), EPSILON);
        assertEquals(15, session.positionAt(3), EPSILON);
        assertTrue(session.isPlaying());
    }

    @Test
    void aMacPositionAThousandTimesTooLargeWasInMilliseconds() throws IOException {
        MediaSession session = MacMediaSource.parse(
                "paused\u001fid\u001fSong\u001fArtist\u001fAlbum\u001f200000\u001f15000000", 0);

        assertEquals(15, session.positionAt(0), EPSILON);
        assertFalse(session.isPlaying());
    }

    @Test
    void stoppedOrEmptyMacAnswersHaveNoSong() throws IOException {
        assertNull(MacMediaSource.parse("stopped\u001fid\u001fSong\u001fArtist\u001fAlbum\u001f200000\u001f0", 0));
        assertNull(MacMediaSource.parse("  ", 0));
        assertThrows(IOException.class, () -> MacMediaSource.parse("playing\u001fid\u001fSong", 0));
        assertThrows(IOException.class,
                () -> MacMediaSource.parse("playing\u001fid\u001fSong\u001fArtist\u001fAlbum\u001fa\u001fb", 0));
    }

    @Test
    void mprisPropertiesBecomeASession() throws IOException {
        Map<String, Object> metadata = new HashMap<String, Object>();
        metadata.put("xesam:title", "Song");
        metadata.put("xesam:artist", Arrays.asList("First", " ", "Second"));
        metadata.put("xesam:album", "Album");
        metadata.put("mpris:length", 200_000_000L);
        metadata.put("mpris:trackid", "/org/mpris/MediaPlayer2/Track/1");
        Map<String, Object> properties = new HashMap<String, Object>();
        properties.put("Metadata", metadata);
        properties.put("Position", 250_000_000L);
        properties.put("PlaybackStatus", "Playing");

        MediaSession session = LinuxMediaSource.parseProperties(properties, 4);

        assertEquals("First, Second", session.artist());
        assertEquals(200, session.duration(), EPSILON);
        assertEquals(200, session.positionAt(4), EPSILON);
        assertTrue(session.isPlaying());
    }

    @Test
    void mprisPlayersWithoutASongHaveNoSession() throws IOException {
        Map<String, Object> properties = new HashMap<String, Object>();
        assertNull(LinuxMediaSource.parseProperties(properties, 0));
        properties.put("Metadata", new HashMap<String, Object>());
        assertNull(LinuxMediaSource.parseProperties(properties, 0));
    }

    @Test
    void playerctlLinesOfAWantedPlayerArePicked() throws IOException {
        PlayerFilter players = new PlayerFilter();
        players.set(this, MediaPlayer.SPOTIFY);
        String output = track("chromium", "Video", "Someone", "Playing") + "\n" + track("spotify", "Song", "Artist", "Paused");

        MediaSession session = new LinuxMediaSource(players).pickPlayerctlTrack(output, 0);

        assertEquals("Song", session.title());
        assertFalse(session.isPlaying());
    }

    @Test
    void aPlayingPlayerctlTrackWinsOverAPausedOne() throws IOException {
        PlayerFilter players = new PlayerFilter();
        players.set(this, MediaPlayer.ANY);
        String output = track("vlc", "Paused One", "A", "Paused") + "\n" + track("mpv", "Playing One", "B", "Playing");

        assertEquals("Playing One", new LinuxMediaSource(players).pickPlayerctlTrack(output, 0).title());
    }

    @Test
    void playerctlEscapedTextAndMicrosecondsAreRead() throws IOException {
        MediaSession session = LinuxMediaSource.parsePlayerctlTrack(track("spotify", "Rock &amp; Roll", "Artist", "Playing"), 0);

        assertEquals("Rock & Roll", session.title());
        assertEquals(180, session.duration(), EPSILON);
        assertEquals(12.5, session.positionAt(0), EPSILON);
        assertThrows(IOException.class, () -> LinuxMediaSource.parsePlayerctlTrack("<track><title>x", 0));
    }

    @Test
    void sessionBusAddressesListSocketsInOrder() {
        assertEquals(Arrays.asList("/run/user/1000/bus", "/tmp/dbus space", "/run/user/1000/other/bus"),
                DBusConnection.socketPaths("unix:path=/run/user/1000/bus;tcp:host=x;unix:guid=1,path=/tmp/dbus%20space",
                        "/run/user/1000/other/", "1000"));
        assertEquals(Arrays.asList("/run/user/42/bus"), DBusConnection.socketPaths(null, "relative", "42"));
    }

    private static String track(String player, String title, String artist, String status) {
        return "<track><player>" + player + "</player><id>1</id><title>" + title + "</title><artist>" + artist
                + "</artist><album>Album</album><duration>180000000</duration><position>12500000</position><status>"
                + status + "</status></track>";
    }
}
