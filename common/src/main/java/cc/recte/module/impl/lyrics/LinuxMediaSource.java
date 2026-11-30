package cc.recte.module.impl.lyrics;

import cc.recte.Recte;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import java.io.File;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Reads MPRIS players on the D-Bus session bus, or through the playerctl program when the bus cannot be reached
 * directly (always on Java 8, which cannot open the bus socket).
 */
final class LinuxMediaSource implements MediaSource {
    private static final Logger LOGGER = LogManager.getLogger(Recte.NAME);
    private static final String MPRIS_PREFIX = "org.mpris.MediaPlayer2.";
    private static final String MPRIS_PATH = "/org/mpris/MediaPlayer2";
    private static final String PROPERTIES = "org.freedesktop.DBus.Properties";
    private static final long TIMEOUT_NANOS = TimeUnit.SECONDS.toNanos(2);
    private static final int MAX_PLAYERS = 64;
    private static final int MAX_OUTPUT_BYTES = 16384;
    private static final String PLAYERCTL_FORMAT = "<track><player>{{markup_escape(playerName)}}</player>"
            + "<id>{{markup_escape(mpris:trackid)}}</id><title>{{markup_escape(title)}}</title>"
            + "<artist>{{markup_escape(artist)}}</artist><album>{{markup_escape(album)}}</album>"
            + "<duration>{{mpris:length}}</duration><position>{{position}}</position>"
            + "<status>{{status}}</status></track>";

    private final PlayerFilter players;
    private volatile DBusConnection connection;
    private Process playerctl;
    private boolean closed;
    private boolean readyLogged;
    private boolean fallbackLogged;
    private boolean flatpakHintLogged;

    LinuxMediaSource(PlayerFilter players) {
        this.players = players;
    }

    @Override
    public MediaSession read() throws IOException, InterruptedException {
        if (isClosed()) {
            return null;
        }
        long deadline = System.nanoTime() + TIMEOUT_NANOS;
        DBusConnection bus = connection;
        if (bus == null) {
            try {
                bus = DBusConnection.connectSession(deadline);
            } catch (IOException e) {
                if (!fallbackLogged) {
                    LOGGER.warn("Lyrics cannot reach the D-Bus session bus ({}); trying playerctl", e.getMessage());
                    fallbackLogged = true;
                }
                return readPlayerctl(e);
            }
            synchronized (this) {
                if (closed) {
                    bus.close();
                    return null;
                }
                connection = bus;
            }
            if (!readyLogged) {
                LOGGER.info("Lyrics read MPRIS players on the D-Bus session bus");
                readyLogged = true;
            }
            fallbackLogged = false;
        }
        try {
            MediaSession session = queryPlayers(bus, deadline);
            if (session == null && !flatpakHintLogged && Files.exists(Paths.get("/.flatpak-info"))) {
                LOGGER.info("The game runs in a Flatpak; if a player is playing, allow its MPRIS name with"
                        + " flatpak override --talk-name");
                flatpakHintLogged = true;
            }
            return session;
        } catch (IOException | InterruptedException e) {
            dropConnection(bus);
            if (e instanceof InterruptedException || isClosed()) {
                throw e;
            }
            throw new IOException("Media player query failed; retrying", e);
        } catch (RuntimeException e) {
            dropConnection(bus);
            if (isClosed()) {
                return null;
            }
            throw new IOException("A media player sent invalid song details", e);
        }
    }

    private MediaSession queryPlayers(DBusConnection bus, long deadline) throws IOException, InterruptedException {
        List<Object> reply = bus.call("org.freedesktop.DBus", "/org/freedesktop/DBus", "org.freedesktop.DBus",
                "ListNames", deadline);
        if (reply == null || reply.size() != 1 || !(reply.get(0) instanceof List)) {
            throw new IOException("The D-Bus session sent an invalid list of names");
        }
        boolean byBusName = players.busNamesSuffice();
        List<String> names = new ArrayList<String>();
        for (Object name : (List<?>) reply.get(0)) {
            if (name instanceof String && isPlayerName((String) name)
                    && (!byBusName || players.matches(playerName((String) name)))) {
                names.add((String) name);
            }
        }
        Collections.sort(names);
        MediaSession best = null;
        for (String name : names.subList(0, Math.min(MAX_PLAYERS, names.size()))) {
            if (!byBusName && !players.matches(playerName(name)) && !identityMatches(bus, name, deadline)) {
                continue;
            }
            List<Object> properties = bus.call(name, MPRIS_PATH, PROPERTIES, "GetAll", deadline,
                    "org.mpris.MediaPlayer2.Player");
            if (properties == null || properties.size() != 1 || !(properties.get(0) instanceof Map)) {
                continue;
            }
            MediaSession session = parseProperties((Map<?, ?>) properties.get(0), System.nanoTime());
            if (session != null && (best == null || session.isPlaying() && !best.isPlaying())) {
                best = session;
            }
            if (best != null && best.isPlaying()) {
                break;
            }
        }
        return best;
    }

    private static boolean isPlayerName(String busName) {
        return busName.startsWith(MPRIS_PREFIX) && busName.length() > MPRIS_PREFIX.length();
    }

    private static String playerName(String busName) {
        return busName.substring(MPRIS_PREFIX.length());
    }

    /** Whether the player's Identity or DesktopEntry names a wanted player. */
    private boolean identityMatches(DBusConnection bus, String name, long deadline)
            throws IOException, InterruptedException {
        List<Object> reply = bus.call(name, MPRIS_PATH, PROPERTIES, "GetAll", deadline, "org.mpris.MediaPlayer2");
        if (reply == null || reply.size() != 1 || !(reply.get(0) instanceof Map)) {
            return false;
        }
        Map<?, ?> identity = (Map<?, ?>) reply.get(0);
        return players.matches(text(identity.get("Identity")), text(identity.get("DesktopEntry")));
    }

    /** The song in a player's org.mpris.MediaPlayer2.Player properties, or null without a title and artist. */
    static MediaSession parseProperties(Map<?, ?> properties, long nanos) throws IOException {
        Object metadata = properties.get("Metadata");
        if (!(metadata instanceof Map)) {
            return null;
        }
        Map<?, ?> tags = (Map<?, ?>) metadata;
        String title = text(tags.get("xesam:title"));
        String artist = text(tags.get("xesam:artist"));
        if (title.isEmpty() || artist.isEmpty()) {
            return null;
        }
        String album = text(tags.get("xesam:album"));
        String id = text(tags.get("mpris:trackid"));
        if (title.length() > 512 || artist.length() > 512 || album.length() > 512 || id.length() > 1024) {
            throw new IOException("A media player sent oversized song details");
        }
        double duration = Math.max(0, seconds(tags.get("mpris:length")));
        double position = Math.max(0, seconds(properties.get("Position")));
        if (duration > 0) {
            position = Math.min(duration, position);
        }
        return new MediaSession(id, title, artist, album, duration, position,
                "Playing".equals(properties.get("PlaybackStatus")), nanos);
    }

    /** A string, or a list of strings (xesam:artist is one) joined with commas. */
    private static String text(Object value) {
        if (value instanceof String) {
            return Strings.strip((String) value);
        }
        if (!(value instanceof List)) {
            return "";
        }
        StringBuilder joined = new StringBuilder();
        for (Object part : (List<?>) value) {
            if (part instanceof String && !Strings.isBlank((String) part)) {
                if (joined.length() > 0) {
                    joined.append(", ");
                }
                joined.append(Strings.strip((String) part));
            }
        }
        return joined.toString();
    }

    /** MPRIS times are microseconds. */
    private static double seconds(Object microseconds) {
        if (microseconds instanceof Double) {
            double value = (Double) microseconds;
            return Double.isNaN(value) || Double.isInfinite(value) ? 0 : value / 1e6;
        }
        return microseconds instanceof Long ? (Long) microseconds / 1e6 : 0;
    }

    private MediaSession readPlayerctl(IOException busFailure) throws IOException, InterruptedException {
        List<String> command = Arrays.asList("playerctl", players.onlySpotify() ? "--player=spotify" : "--all-players",
                "metadata", "--format", PLAYERCTL_FORMAT);
        Process started;
        synchronized (this) {
            if (closed) {
                return null;
            }
            try {
                started = new ProcessBuilder(command).redirectError(new File("/dev/null")).start();
            } catch (IOException e) {
                IOException failure = new IOException("Lyrics need the desktop D-Bus session or playerctl ("
                        + busFailure.getMessage() + ")", e);
                failure.addSuppressed(busFailure);
                throw failure;
            }
            playerctl = started;
        }
        try {
            ProcessOutput output = ProcessOutput.collect(started, TimeUnit.NANOSECONDS.toMillis(TIMEOUT_NANOS),
                    MAX_OUTPUT_BYTES);
            if (output.exitCode != 0) {
                return null;
            }
            if (output.stdout.length > MAX_OUTPUT_BYTES) {
                throw new IOException("playerctl printed over " + MAX_OUTPUT_BYTES + " bytes of song details");
            }
            return pickPlayerctlTrack(new String(output.stdout, StandardCharsets.UTF_8), System.nanoTime());
        } finally {
            started.destroyForcibly();
            synchronized (this) {
                playerctl = null;
            }
        }
    }

    /** One track per line of playerctl's output; a wanted player's playing track wins. */
    MediaSession pickPlayerctlTrack(String output, long nanos) throws IOException {
        MediaSession best = null;
        String[] lines = output.split("\\R");
        for (int i = 0; i < Math.min(32, lines.length); i++) {
            String line = lines[i];
            if (Strings.isBlank(line) || !players.matches(playerctlPlayer(line))) {
                continue;
            }
            MediaSession session = parsePlayerctlTrack(line, nanos);
            if (session != null && (best == null || session.isPlaying() && !best.isPlaying())) {
                best = session;
            }
        }
        return best;
    }

    /** playerctl's player name for the line; Spotify if it printed none, as with --player=spotify. */
    private static String playerctlPlayer(String line) {
        int start = line.indexOf("<player>");
        int end = line.indexOf("</player>");
        return start >= 0 && end >= start ? line.substring(start + "<player>".length(), end) : "spotify";
    }

    static MediaSession parsePlayerctlTrack(String xml, long nanos) throws IOException {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            DocumentBuilder builder = factory.newDocumentBuilder();
            // The default handler prints parse errors to stderr; this one only throws them.
            builder.setErrorHandler(new DefaultHandler());
            Element track = builder.parse(new InputSource(new StringReader(xml))).getDocumentElement();
            String title = child(track, "title");
            String artist = child(track, "artist");
            if (title.isEmpty() || artist.isEmpty()) {
                return null;
            }
            return new MediaSession(child(track, "id"), title, artist, child(track, "album"),
                    number(track, "duration") / 1e6, number(track, "position") / 1e6,
                    child(track, "status").equals("Playing"), nanos);
        } catch (ParserConfigurationException | SAXException | IllegalArgumentException e) {
            throw new IOException("playerctl printed invalid song details", e);
        }
    }

    private static String child(Element parent, String name) {
        NodeList nodes = parent.getElementsByTagName(name);
        return nodes.getLength() == 0 ? "" : Strings.strip(nodes.item(0).getTextContent());
    }

    private static double number(Element parent, String name) {
        String text = child(parent, name);
        return text.isEmpty() ? 0 : Double.parseDouble(text);
    }

    private synchronized boolean isClosed() {
        return closed;
    }

    private synchronized void dropConnection(DBusConnection bus) {
        if (connection == bus) {
            connection = null;
        }
        bus.close();
    }

    @Override
    public void close() {
        DBusConnection bus;
        Process running;
        synchronized (this) {
            closed = true;
            bus = connection;
            connection = null;
            running = playerctl;
        }
        if (bus != null) {
            bus.close();
        }
        if (running != null) {
            running.destroyForcibly();
        }
    }
}
