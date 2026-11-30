package cc.recte.module.impl.lyrics;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LyricsServiceTest {
    private static final String SYNCED = "{\"syncedLyrics\":\"[00:01.00]Hello\"}";

    @Test
    void withoutASongTheStatusAsksForOne() {
        LyricsService service = service(() -> null, new CountingHttp(200, SYNCED), MediaPlayer.RIFF);

        service.poll();

        assertEquals("Play a song in Riff", service.snapshot().status());
        assertNull(service.snapshot().playback());
    }

    @Test
    void aNewSongIsLookedUpOnceAndThenServedFromTheCache() {
        CountingHttp http = new CountingHttp(200, SYNCED);
        LyricsService service = service(() -> song("Song", true), http, MediaPlayer.SPOTIFY);

        service.poll();
        assertEquals("Looking up lyrics...", service.snapshot().status());
        service.poll();
        service.poll();

        assertEquals("Synced lyrics", service.snapshot().status());
        assertEquals("Hello", service.snapshot().lyrics().timed().cues().get(0).text());
        assertEquals(1, http.urls.size());
    }

    @Test
    void aPausedSongSaysSo() {
        LyricsService service = service(() -> song("Song", false), new CountingHttp(200, SYNCED), MediaPlayer.SPOTIFY);

        service.poll();
        service.poll();

        assertEquals("Paused: Synced lyrics", service.snapshot().status());
    }

    @Test
    void aPlayerErrorBecomesTheStatus() {
        LyricsService service = service(() -> {
            throw new IOException("Windows media request timed out");
        }, new CountingHttp(200, SYNCED), MediaPlayer.SPOTIFY);

        service.poll();

        assertEquals("Windows media request timed out", service.snapshot().status());
    }

    @Test
    void aThrottledLookupHoldsBackTheNextSong() {
        CountingHttp http = new CountingHttp(429, "");
        String[] title = {"First"};
        LyricsService service = service(() -> song(title[0], true), http, MediaPlayer.SPOTIFY);

        service.poll();
        service.poll();
        title[0] = "Second";
        service.poll();
        service.poll();

        assertEquals(1, http.urls.size());
        assertEquals("Looking up lyrics...", service.snapshot().status());
    }

    @Test
    void closingStopsTheWorker() {
        boolean[] closed = {false};
        LyricsService service = new LyricsService(players(MediaPlayer.SPOTIFY), new MediaSource() {
            @Override
            public MediaSession read() {
                return song("Song", true);
            }

            @Override
            public void close() {
                closed[0] = true;
            }
        }, new LrclibClient(new CountingHttp(200, SYNCED)), Runnable::run, () -> { });

        service.close();
        service.poll();

        assertEquals("Lyrics stopped", service.snapshot().status());
        assertTrue(closed[0]);
    }

    private static LyricsService service(Reader reader, CountingHttp http, MediaPlayer player) {
        return new LyricsService(players(player), new MediaSource() {
            @Override
            public MediaSession read() throws IOException {
                return reader.read();
            }

            @Override
            public void close() {
            }
        }, new LrclibClient(http), Runnable::run, () -> { });
    }

    private static PlayerFilter players(MediaPlayer player) {
        PlayerFilter players = new PlayerFilter();
        players.set(new Object(), player);
        return players;
    }

    private static MediaSession song(String title, boolean playing) {
        return new MediaSession("", title, "Artist", "", 200, 10, playing, System.nanoTime());
    }

    private interface Reader {
        MediaSession read() throws IOException;
    }

    private static final class CountingHttp implements LrclibClient.Http {
        final List<String> urls = new ArrayList<String>();
        private final int status;
        private final String body;

        CountingHttp(int status, String body) {
            this.status = status;
            this.body = body;
        }

        @Override
        public LrclibClient.Response get(String url) {
            urls.add(url);
            return new LrclibClient.Response(status, null, body);
        }
    }
}
