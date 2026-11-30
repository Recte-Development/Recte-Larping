package cc.recte.module.impl.lyrics;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerFilterTest {
    private final Object world = new Object();
    private final Object island = new Object();

    @Test
    void withNoUsersSpotifyIsWanted() {
        PlayerFilter players = new PlayerFilter();

        assertTrue(players.isEmpty());
        assertTrue(players.onlySpotify());
        assertTrue(players.matches("Spotify.exe"));
        assertFalse(players.matches("MSEdge"));
    }

    @Test
    void everyUsersPlayerIsWanted() {
        PlayerFilter players = new PlayerFilter();
        players.set(world, MediaPlayer.RIFF);
        players.set(island, MediaPlayer.SPOTIFY);

        assertEquals("Spotify or Riff", players.describe());
        assertTrue(players.matches("riff-player"));
        assertTrue(players.matches(null, "", "com.spotify.Client"));
        assertFalse(players.matches("sonora"));
    }

    @Test
    void youTubeMusicGoesByItsAppNames() {
        PlayerFilter players = new PlayerFilter();
        players.set(world, MediaPlayer.YOUTUBE_MUSIC);

        assertTrue(players.matches("com.github.th-ch.youtube-music"));
        assertTrue(players.matches("YTMDesktop"));
        assertTrue(players.matches("Pear Desktop"));
        assertFalse(players.busNamesSuffice());
    }

    @Test
    void anyPlayerMatchesEveryNameButBlanks() {
        PlayerFilter players = new PlayerFilter();
        players.set(world, MediaPlayer.ANY);

        assertTrue(players.matches("MSEdge"));
        assertFalse(players.matches(" "));
        assertTrue(players.busNamesSuffice());
        assertEquals("a media player", players.describe());
    }

    @Test
    void removingTheLastUserEmptiesTheFilter() {
        PlayerFilter players = new PlayerFilter();
        players.set(world, MediaPlayer.SONORA);

        assertFalse(players.remove(island));
        assertTrue(players.remove(world));
        assertTrue(players.isEmpty());
        assertEquals("Spotify", players.describe());
    }

    @Test
    void labelsRoundTrip() {
        for (MediaPlayer player : MediaPlayer.values()) {
            assertEquals(player, MediaPlayer.byLabel(player.label()));
        }
        assertEquals(MediaPlayer.SPOTIFY, MediaPlayer.byLabel("Winamp"));
    }
}
