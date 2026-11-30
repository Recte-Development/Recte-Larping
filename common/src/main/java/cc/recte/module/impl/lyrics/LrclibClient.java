package cc.recte.module.impl.lyrics;

import cc.recte.Recte;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UnsupportedEncodingException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.Duration;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Looks songs up on lrclib.net: /api/get with the title, artist, album and duration, then /api/search when that
 * has no timed lyrics. Blocking, with connect and read timeouts; only the lyrics worker calls it.
 */
final class LrclibClient {
    private static final Logger LOGGER = LogManager.getLogger(Recte.NAME);
    private static final String API = "https://lrclib.net/api/";
    private static final String USER_AGENT = "Recte (https://recte.cc)";
    private static final int CONNECT_TIMEOUT_MILLIS = 4000;
    private static final int READ_TIMEOUT_MILLIS = 10000;
    private static final int MAX_RESPONSE_BYTES = 512 * 1024;
    private static final int MAX_SEARCH_RESULTS = 100;
    private static final int MAX_PLAIN_LINES = 512;
    private static final int MAX_PLAIN_LINE_CODE_POINTS = 96;
    /** Pause before the search that follows a miss, to go easy on the provider. */
    private static final long SEARCH_DELAY_MILLIS = 300;
    private static final String RETRY_SOON = "Lyrics lookup failed; retrying shortly";
    /** "(Official Video)", "[Lyrics]", "\u3010MV\u3011" and the like, which video titles add to a song's. */
    private static final Pattern VIDEO_TAG = Pattern.compile("(?iu)\\s*[(\\[\u3010][^)\\]\u3011]*"
            + "\\b(official|video|audio|lyrics?|visuali[sz]er|m/?v|hd|hq|4k)\\b[^)\\]\u3011]*[)\\]\u3011]");
    /** YouTube's generated "Artist - Topic" channels. */
    private static final Pattern TOPIC_CHANNEL = Pattern.compile("(?iu)\\s*-\\s*topic$");
    private static final Pattern WHITESPACE = Pattern.compile("(?U)\\s+");

    private final Http http;

    LrclibClient() {
        this(LrclibClient::request);
    }

    LrclibClient(Http http) {
        this.http = http;
    }

    /** Never throws for a failed lookup: the result's status says what went wrong and when to try again. */
    LyricsResult fetch(MediaSession session) throws InterruptedException {
        MediaSession song = cleaned(session);
        try {
            Response response = http.get(getUrl(song));
            LyricsResult found = parse(response);
            boolean searchNext = response.status == 404
                    || response.status == 200 && found.timed() == null && found != LyricsResult.INSTRUMENTAL;
            if (!searchNext) {
                return found;
            }
            Thread.sleep(SEARCH_DELAY_MILLIS);
            LyricsResult searched = search(song);
            if (searched.timed() == null && !found.plain().isEmpty()) {
                String status = searched.isThrottled() ? searched.status() + "; showing untimed lyrics"
                        : found.status();
                return new LyricsResult(null, found.plain(), status, searched.retryAfterSeconds(),
                        searched.isThrottled());
            }
            return searched;
        } catch (IOException | RuntimeException e) {
            LOGGER.info("Lyrics lookup on lrclib.net failed: {}", e.toString());
            return LyricsResult.failed(RETRY_SOON, 30);
        }
    }

    private LyricsResult search(MediaSession song) {
        try {
            Response response = http.get(searchUrl(song));
            return response.status == 200 ? bestMatch(response.body, song) : parse(response);
        } catch (IOException | RuntimeException e) {
            LOGGER.info("Lyrics search on lrclib.net failed: {}", e.toString());
            return LyricsResult.failed(RETRY_SOON, 30);
        }
    }

    static String getUrl(MediaSession song) {
        StringBuilder url = new StringBuilder(API).append("get?track_name=").append(encode(song.title()))
                .append("&artist_name=").append(encode(song.artist()));
        if (!Strings.isBlank(song.album())) {
            url.append("&album_name=").append(encode(song.album()));
        }
        if (song.duration() > 0) {
            url.append("&duration=").append(Math.round(song.duration()));
        }
        return url.toString();
    }

    static String searchUrl(MediaSession song) {
        return API + "search?track_name=" + encode(song.title()) + "&artist_name=" + encode(song.artist());
    }

    private static String encode(String value) {
        try {
            return URLEncoder.encode(value, StandardCharsets.UTF_8.name());
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException("This JVM cannot encode UTF-8", e);
        }
    }

    /**
     * The song as lrclib.net likely lists it: without the "(Official Video)" style tags of video titles, the
     * " - Topic" of YouTube's generated channels, or an "Artist - " that repeats the artist in the title.
     */
    static MediaSession cleaned(MediaSession session) {
        String artist = Strings.strip(TOPIC_CHANNEL.matcher(session.artist()).replaceFirst(""));
        String title = Strings.strip(VIDEO_TAG.matcher(session.title()).replaceAll(""));
        String artistPrefix = artist + " - ";
        if (title.length() > artistPrefix.length()
                && normalize(title.substring(0, artistPrefix.length())).equals(normalize(artistPrefix))) {
            title = Strings.strip(title.substring(artistPrefix.length()));
        }
        if (title.isEmpty() || artist.isEmpty()) {
            return session;
        }
        boolean unchanged = title.equals(session.title()) && artist.equals(session.artist());
        return unchanged ? session : session.withSong(title, artist);
    }

    static LyricsResult parse(Response response) {
        switch (response.status) {
            case 200:
                return parseLyrics(new JsonParser().parse(response.body).getAsJsonObject());
            case 404:
                return LyricsResult.NOT_FOUND;
            case 429:
                return LyricsResult.throttled("Lyrics lookup rate limited",
                        retryAfterSeconds(response.retryAfter, 60, Instant.now()));
            case 503:
                return LyricsResult.throttled("Lyrics provider busy; retrying shortly",
                        retryAfterSeconds(response.retryAfter, 2, Instant.now()));
            default:
                return LyricsResult.failed("Lyrics provider unavailable (HTTP " + response.status + ")", 30);
        }
    }

    /** Throws {@link IllegalArgumentException} for oversized synced lyrics. */
    static LyricsResult parseLyrics(JsonObject song) {
        JsonElement instrumental = song.get("instrumental");
        if (instrumental != null && instrumental.isJsonPrimitive() && instrumental.getAsBoolean()) {
            return LyricsResult.INSTRUMENTAL;
        }
        String synced = string(song, "syncedLyrics");
        if (synced != null) {
            TimedLyrics timed = TimedLyrics.parse(synced);
            if (!timed.cues().isEmpty()) {
                return LyricsResult.synced(timed);
            }
        }
        String plain = string(song, "plainLyrics");
        if (plain != null) {
            List<String> lines = new ArrayList<String>();
            for (String line : plain.split("\\R")) {
                if (Strings.isBlank(line)) {
                    continue;
                }
                if (lines.size() == MAX_PLAIN_LINES) {
                    break;
                }
                lines.add(Strings.limit(TimedLyrics.UNPRINTABLE.matcher(Strings.strip(line)).replaceAll(""),
                        MAX_PLAIN_LINE_CODE_POINTS));
            }
            if (!lines.isEmpty()) {
                return LyricsResult.untimed(lines);
            }
        }
        return LyricsResult.NOT_FOUND;
    }

    /**
     * The search result that is the same song: the same title and artist, and within two seconds of its length
     * (or on the same album when the player gives no length). Timed lyrics win, then the album, then the length.
     */
    static LyricsResult bestMatch(String body, MediaSession song) {
        JsonArray results = new JsonParser().parse(body).getAsJsonArray();
        if (results.size() > MAX_SEARCH_RESULTS) {
            return LyricsResult.failed("Lyrics provider returned too many matches", 30);
        }
        LyricsResult best = null;
        double bestScore = Double.MAX_VALUE;
        for (JsonElement element : results) {
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject candidate = element.getAsJsonObject();
            try {
                if (!fieldMatches(candidate, "trackName", song.title())
                        || !fieldMatches(candidate, "artistName", song.artist())) {
                    continue;
                }
                JsonElement durationField = candidate.get("duration");
                double duration = durationField == null || durationField.isJsonNull() ? 0 : durationField.getAsDouble();
                if (!(duration > 0) || Double.isInfinite(duration)) {
                    continue;
                }
                boolean sameAlbum = !Strings.isBlank(song.album())
                        && fieldMatches(candidate, "albumName", song.album());
                double lengthGap = song.duration() > 0 ? Math.abs(duration - song.duration()) : 0;
                if (song.duration() > 0 ? lengthGap > 2 : !sameAlbum) {
                    continue;
                }
                LyricsResult lyrics = parseLyrics(candidate);
                if (lyrics.timed() == null && lyrics.plain().isEmpty()) {
                    continue;
                }
                double score = lengthGap + (sameAlbum ? 0 : 10) + (lyrics.timed() == null ? 100 : 0);
                if (score < bestScore) {
                    bestScore = score;
                    best = lyrics;
                }
            } catch (RuntimeException e) {
                // A result with fields of the wrong type, or lyrics too large to parse, is passed over.
            }
        }
        return best == null ? LyricsResult.NOT_FOUND : best;
    }

    private static boolean fieldMatches(JsonObject object, String field, String expected) {
        String value = string(object, field);
        return value != null && normalize(value).equals(normalize(expected));
    }

    /** Null when absent or JSON null. */
    private static String string(JsonObject object, String field) {
        JsonElement value = object.get(field);
        return value == null || value.isJsonNull() ? null : value.getAsString();
    }

    /** For comparing names: compatibility forms, lower case, plain quotes and dashes, single spaces. */
    static String normalize(String text) {
        String folded = Normalizer.normalize(text, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT)
                .replace('\u2019', '\'').replace('\u2018', '\'').replace('\u2013', '-').replace('\u2014', '-');
        return Strings.strip(WHITESPACE.matcher(folded).replaceAll(" "));
    }

    /** A Retry-After value, either seconds or an HTTP date; at least 1, and 60 when it cannot be read. */
    static long retryAfterSeconds(String header, long absent, Instant now) {
        if (header == null) {
            return absent;
        }
        try {
            return Math.max(1, Long.parseLong(header.trim()));
        } catch (NumberFormatException e) {
            try {
                Instant until = ZonedDateTime.parse(header.trim(), DateTimeFormatter.RFC_1123_DATE_TIME).toInstant();
                return Math.max(1, Duration.between(now, until).getSeconds());
            } catch (DateTimeParseException notADate) {
                return 60;
            }
        }
    }

    private static Response request(String url) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setConnectTimeout(CONNECT_TIMEOUT_MILLIS);
        connection.setReadTimeout(READ_TIMEOUT_MILLIS);
        connection.setRequestProperty("User-Agent", USER_AGENT);
        connection.setRequestProperty("Accept", "application/json");
        int status = connection.getResponseCode();
        try (InputStream body = status >= 400 ? connection.getErrorStream() : connection.getInputStream()) {
            return new Response(status, connection.getHeaderField("Retry-After"), body == null ? "" : read(body));
        }
    }

    private static String read(InputStream body) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int read;
        while ((read = body.read(buffer)) > 0) {
            if (bytes.size() + read > MAX_RESPONSE_BYTES) {
                throw new IOException("lrclib.net sent more than " + MAX_RESPONSE_BYTES + " bytes");
            }
            bytes.write(buffer, 0, read);
        }
        return new String(bytes.toByteArray(), StandardCharsets.UTF_8);
    }

    interface Http {
        Response get(String url) throws IOException;
    }

    /** One HTTP answer: its status, Retry-After header (null when absent) and body. */
    static final class Response {
        final int status;
        final String retryAfter;
        final String body;

        Response(int status, String retryAfter, String body) {
            this.status = status;
            this.retryAfter = retryAfter;
            this.body = body;
        }
    }
}
