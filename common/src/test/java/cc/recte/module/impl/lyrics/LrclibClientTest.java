package cc.recte.module.impl.lyrics;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Responses follow the shape lrclib.net sent for a recorded lookup; the lyrics are made up. */
class LrclibClientTest {
    private static final String SYNCED = "{\"id\":7,\"trackName\":\"Paper Lanterns\",\"artistName\":\"The Example Band\","
            + "\"albumName\":\"Night Market\",\"duration\":201.0,\"instrumental\":false,"
            + "\"plainLyrics\":\"Paper lanterns rise\\nOver the river\","
            + "\"syncedLyrics\":\"[00:12.30]Paper lanterns rise\\n[00:15.80]Over the river\\n[00:19.00]\"}";
    private static final String PLAIN = "{\"id\":8,\"trackName\":\"Paper Lanterns\",\"artistName\":\"The Example Band\","
            + "\"albumName\":\"Night Market\",\"duration\":201.0,\"instrumental\":false,"
            + "\"plainLyrics\":\"  Paper lanterns rise \\n\\n\\u00a7Over the river\\n\",\"syncedLyrics\":null}";

    @Test
    void syncedLyricsComeWithTheirCues() {
        LyricsResult result = LrclibClient.parseLyrics(json(SYNCED));

        assertEquals("Synced lyrics", result.status());
        assertEquals(3, result.timed().cues().size());
        assertEquals("Over the river", result.timed().cues().get(1).text());
        assertEquals(0, result.retryAfterSeconds());
    }

    @Test
    void plainLyricsLoseBlankLinesControlCharactersAndSpaces() {
        LyricsResult result = LrclibClient.parseLyrics(json(PLAIN));

        assertNull(result.timed());
        assertEquals(Arrays.asList("Paper lanterns rise", "Over the river"), result.plain());
        assertEquals("Lyrics available without timing", result.status());
    }

    @Test
    void instrumentalsAndEmptyAnswersHaveNoLyrics() {
        assertSame(LyricsResult.INSTRUMENTAL, LrclibClient.parseLyrics(json("{\"instrumental\":true,\"plainLyrics\":\"la\"}")));
        assertSame(LyricsResult.NOT_FOUND, LrclibClient.parseLyrics(json("{\"syncedLyrics\":\"[ar:x]\",\"plainLyrics\":\" \"}")));
        assertEquals(600, LyricsResult.NOT_FOUND.retryAfterSeconds());
    }

    @Test
    void httpStatusesBecomeResults() {
        assertSame(LyricsResult.NOT_FOUND, LrclibClient.parse(response(404, null, "{}")));

        LyricsResult limited = LrclibClient.parse(response(429, "120", ""));
        assertEquals("Lyrics lookup rate limited", limited.status());
        assertEquals(120, limited.retryAfterSeconds());
        assertTrue(limited.isThrottled());
        assertEquals(60, LrclibClient.parse(response(429, null, "")).retryAfterSeconds());

        LyricsResult busy = LrclibClient.parse(response(503, null, ""));
        assertEquals(2, busy.retryAfterSeconds());
        assertTrue(busy.isThrottled());

        LyricsResult broken = LrclibClient.parse(response(500, null, ""));
        assertEquals("Lyrics provider unavailable (HTTP 500)", broken.status());
        assertEquals(30, broken.retryAfterSeconds());
        assertFalse(broken.isThrottled());
    }

    @Test
    void retryAfterTakesSecondsOrAnHttpDate() {
        Instant now = Instant.parse("2026-11-30T12:00:00Z");
        String inNinetySeconds = DateTimeFormatter.RFC_1123_DATE_TIME.format(now.plusSeconds(90).atZone(ZoneOffset.UTC));

        assertEquals(1, LrclibClient.retryAfterSeconds("0", 60, now));
        assertEquals(45, LrclibClient.retryAfterSeconds(" 45 ", 60, now));
        assertEquals(90, LrclibClient.retryAfterSeconds(inNinetySeconds, 60, now));
        assertEquals(60, LrclibClient.retryAfterSeconds("soon", 2, now));
        assertEquals(2, LrclibClient.retryAfterSeconds(null, 2, now));
    }

    @Test
    void videoTitleDecorationsAreDropped() {
        MediaSession cleaned = LrclibClient.cleaned(song("Paper Lanterns (Official Video) [HD]", "The Example Band - Topic", ""));

        assertEquals("Paper Lanterns", cleaned.title());
        assertEquals("The Example Band", cleaned.artist());
    }

    @Test
    void anArtistRepeatedInTheTitleIsDropped() {
        assertEquals("Paper Lanterns", LrclibClient.cleaned(song("the example band - Paper Lanterns", "The Example Band", "")).title());
    }

    @Test
    void titlesThatWouldCleanToNothingStay() {
        MediaSession session = song("(Official Audio)", "The Example Band", "");

        assertSame(session, LrclibClient.cleaned(session));
        MediaSession plain = song("Paper Lanterns", "The Example Band", "");
        assertSame(plain, LrclibClient.cleaned(plain));
    }

    @Test
    void lookupUrlsCarryTheSongAndRoundedLength() {
        assertEquals("https://lrclib.net/api/get?track_name=Paper+Lanterns&artist_name=The+Example+Band"
                        + "&album_name=Night+Market&duration=202",
                LrclibClient.getUrl(new MediaSession("", "Paper Lanterns", "The Example Band", "Night Market", 201.6, 0, true, 0)));
        assertEquals("https://lrclib.net/api/get?track_name=%C3%89t%C3%A9&artist_name=A%26B",
                LrclibClient.getUrl(new MediaSession("", "\u00c9t\u00e9", "A&B", " ", 0, 0, true, 0)));
        assertEquals("https://lrclib.net/api/search?track_name=Paper+Lanterns&artist_name=The+Example+Band",
                LrclibClient.searchUrl(song("Paper Lanterns", "The Example Band", "Night Market")));
    }

    @Test
    void theBestSearchMatchIsTimedThenOnTheAlbumThenClosestInLength() {
        String results = "[" + result("Paper Lanterns", "The Example Band", "Other", 200.0, true) + ","
                + result("Paper Lanterns", "The Example Band", "Night Market", 202.5, false) + ","
                + result("Paper Lanterns", "The Example Band", "Night Market", 201.5, true) + ","
                + result("Paper Lanterns", "The Example Band", "Night Market", 205.0, true) + ","
                + result("Other Song", "The Example Band", "Night Market", 201.0, true) + "]";

        LyricsResult best = LrclibClient.bestMatch(results, song("Paper Lanterns", "the  example band", "Night Market"));

        assertEquals("[00:01.00]Night Market 201.5", lineOf(best));
    }

    @Test
    void withoutALengthOnlySameAlbumResultsMatch() {
        String results = "[" + result("Paper Lanterns", "The Example Band", "Other", 200.0, true) + "]";
        MediaSession noLength = new MediaSession("", "Paper Lanterns", "The Example Band", "Night Market", 0, 0, true, 0);

        assertSame(LyricsResult.NOT_FOUND, LrclibClient.bestMatch(results, noLength));
        assertSame(LyricsResult.NOT_FOUND, LrclibClient.bestMatch("[{\"trackName\":3},{}]", noLength));
    }

    @Test
    void tooManySearchResultsAreRefused() {
        List<String> many = new ArrayList<String>();
        for (int i = 0; i < 101; i++) {
            many.add("{}");
        }

        LyricsResult result = LrclibClient.bestMatch("[" + String.join(",", many) + "]", song("a", "b", ""));

        assertEquals("Lyrics provider returned too many matches", result.status());
    }

    @Test
    void aTimedAnswerNeedsNoSearch() throws InterruptedException {
        FakeHttp http = new FakeHttp(response(200, null, SYNCED));

        LyricsResult result = new LrclibClient(http).fetch(song("Paper Lanterns", "The Example Band", "Night Market"));

        assertEquals("Synced lyrics", result.status());
        assertEquals(1, http.urls.size());
        assertTrue(http.urls.get(0).startsWith("https://lrclib.net/api/get?"));
    }

    @Test
    void aMissIsSearchedFor() throws InterruptedException {
        FakeHttp http = new FakeHttp(response(404, null, "{}"),
                response(200, null, "[" + result("Paper Lanterns", "The Example Band", "Night Market", 201.0, true) + "]"));

        LyricsResult result = new LrclibClient(http).fetch(song("Paper Lanterns", "The Example Band", "Night Market"));

        assertEquals("[00:01.00]Night Market 201.0", lineOf(result));
        assertTrue(http.urls.get(1).startsWith("https://lrclib.net/api/search?"));
    }

    @Test
    void untimedLyricsStayWhenTheSearchFindsNothingTimed() throws InterruptedException {
        LrclibClient client = new LrclibClient(new FakeHttp(response(200, null, PLAIN), response(200, null, "[]")));

        LyricsResult result = client.fetch(song("Paper Lanterns", "The Example Band", "Night Market"));

        assertEquals(Arrays.asList("Paper lanterns rise", "Over the river"), result.plain());
        assertEquals("Lyrics available without timing", result.status());
        assertEquals(600, result.retryAfterSeconds());
    }

    @Test
    void aThrottledSearchKeepsTheUntimedLyricsAndTheWait() throws InterruptedException {
        LrclibClient client = new LrclibClient(new FakeHttp(response(200, null, PLAIN), response(429, "30", "")));

        LyricsResult result = client.fetch(song("Paper Lanterns", "The Example Band", "Night Market"));

        assertEquals(2, result.plain().size());
        assertEquals("Lyrics lookup rate limited; showing untimed lyrics", result.status());
        assertEquals(30, result.retryAfterSeconds());
        assertTrue(result.isThrottled());
    }

    @Test
    void networkFailuresRetrySoon() throws InterruptedException {
        LyricsResult result = new LrclibClient(url -> {
            throw new IOException("connection refused");
        }).fetch(song("Paper Lanterns", "The Example Band", ""));

        assertEquals("Lyrics lookup failed; retrying shortly", result.status());
        assertEquals(30, result.retryAfterSeconds());
    }

    @Test
    void namesCompareWithoutCaseQuoteStyleOrExtraSpaces() {
        assertEquals(LrclibClient.normalize("Don't  Stop \u2013 Now"), LrclibClient.normalize("DON\u2019T stop - now "));
    }

    private static String result(String title, String artist, String album, double duration, boolean synced) {
        String line = "[00:01.00]" + album + " " + duration;
        return "{\"trackName\":\"" + title + "\",\"artistName\":\"" + artist + "\",\"albumName\":\"" + album
                + "\",\"duration\":" + duration + ",\"instrumental\":false,\"plainLyrics\":\"" + album + " " + duration
                + "\",\"syncedLyrics\":" + (synced ? "\"" + line + "\"" : "null") + "}";
    }

    /** The first line of the result, written back as its LRC line for a readable comparison. */
    private static String lineOf(LyricsResult result) {
        TimedLyrics.Cue cue = result.timed().cues().get(0);
        return String.format(Locale.ROOT, "[00:%05.2f]%s", cue.seconds(), cue.text());
    }

    private static MediaSession song(String title, String artist, String album) {
        return new MediaSession("", title, artist, album, 201, 0, true, 0);
    }

    private static JsonObject json(String text) {
        return new JsonParser().parse(text).getAsJsonObject();
    }

    private static LrclibClient.Response response(int status, String retryAfter, String body) {
        return new LrclibClient.Response(status, retryAfter, body);
    }

    private static final class FakeHttp implements LrclibClient.Http {
        final List<String> urls = new ArrayList<String>();
        private final Deque<LrclibClient.Response> responses;

        FakeHttp(LrclibClient.Response... responses) {
            this.responses = new ArrayDeque<LrclibClient.Response>(Arrays.asList(responses));
        }

        @Override
        public LrclibClient.Response get(String url) {
            urls.add(url);
            return responses.removeFirst();
        }
    }
}
