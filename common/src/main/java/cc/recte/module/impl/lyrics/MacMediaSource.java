package cc.recte.module.impl.lyrics;

import cc.recte.Recte;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Asks the Spotify app what it plays through AppleScript (/usr/bin/osascript). macOS has no system-wide media
 * session that other apps may read, so this is the only player it supports, and the first query makes macOS ask
 * whether the launcher may control Spotify.
 */
final class MacMediaSource implements MediaSource {
    private static final Logger LOGGER = LogManager.getLogger(Recte.NAME);
    /** Returns the player state and the track's id, name, artist, album, duration and position, split by U+001F. */
    private static final String[] SCRIPT = {
            "if not (running of application id \"com.spotify.client\") then return \"\"",
            "tell application id \"com.spotify.client\"",
            "set d to character id 31",
            "try",
            "set t to current track",
            "return (player state as text) & d & (id of t) & d & (name of t) & d & (artist of t) & d & (album of t)"
                    + " & d & ((duration of t) as integer) & d & ((player position * 1000) as integer)",
            "on error number n",
            "if n is -1743 or n is -1744 then error number n",
            "return \"\"",
            "end try",
            "end tell"
    };
    private static final int MAX_OUTPUT_BYTES = 16384;
    private static final long TIMEOUT_MILLIS = 3000;
    /** Pause after Spotify had nothing to say, or refused to answer, before asking again. */
    private static final long QUIET_NANOS = TimeUnit.SECONDS.toNanos(3);

    private final PlayerFilter players;
    private boolean closed;
    private Process process;
    private long quietUntil = System.nanoTime();
    private IOException quietFailure;
    private boolean playerWarned;
    private boolean missingWarned;
    private boolean refusalWarned;
    private boolean readyLogged;

    MacMediaSource(PlayerFilter players) {
        this.players = players;
    }

    @Override
    public MediaSession read() throws IOException, InterruptedException {
        if (isClosed()) {
            return null;
        }
        if (!players.matches("Spotify")) {
            if (!playerWarned) {
                LOGGER.info("Lyrics on macOS read the Spotify app only; {} cannot be read", players.describe());
                playerWarned = true;
            }
            throw new IOException("On macOS, lyrics read the Spotify app; set Player to Spotify or Any Player");
        }
        playerWarned = false;
        if (System.nanoTime() - quietUntil < 0) {
            if (quietFailure != null) {
                throw quietFailure;
            }
            return null;
        }
        quietFailure = null;
        if (!spotifyInstalled()) {
            if (!missingWarned) {
                LOGGER.info("Spotify.app is in neither /Applications nor ~/Applications");
                missingWarned = true;
            }
            throw new IOException("Spotify desktop app not found in Applications");
        }
        missingWarned = false;
        String output;
        try {
            output = runScript();
        } catch (AutomationRefused e) {
            quietFailure = e;
            quietUntil = System.nanoTime() + QUIET_NANOS;
            throw e;
        }
        if (output == null) {
            return null;
        }
        if (output.isEmpty()) {
            quietUntil = System.nanoTime() + QUIET_NANOS;
        }
        MediaSession session = parse(output, System.nanoTime());
        if (!readyLogged) {
            LOGGER.info("Lyrics read the Spotify app through AppleScript");
            readyLogged = true;
        }
        refusalWarned = false;
        return session;
    }

    /** The script's output, stripped; empty when Spotify is not running or has no track; null once closed. */
    private String runScript() throws IOException, InterruptedException {
        List<String> command = new ArrayList<String>();
        command.add("/usr/bin/osascript");
        for (String line : SCRIPT) {
            command.add("-e");
            command.add(line);
        }
        ProcessBuilder builder = new ProcessBuilder(command);
        builder.environment().put("LANG", "en_US.UTF-8");
        builder.environment().put("LC_ALL", "en_US.UTF-8");
        Process started;
        synchronized (this) {
            if (closed) {
                return null;
            }
            try {
                started = builder.start();
            } catch (IOException e) {
                throw new IOException("Cannot run osascript to read Spotify", e);
            }
            process = started;
        }
        try {
            ProcessOutput output = ProcessOutput.collect(started, TIMEOUT_MILLIS, MAX_OUTPUT_BYTES);
            if (output.stdout.length > MAX_OUTPUT_BYTES) {
                throw new IOException("Spotify's song details are over " + MAX_OUTPUT_BYTES + " bytes");
            }
            if (output.exitCode == 0) {
                return Strings.strip(new String(output.stdout, StandardCharsets.UTF_8));
            }
            String error = Strings.strip(new String(output.stderr, StandardCharsets.UTF_8));
            // -1743: the user has not allowed Apple events to Spotify; -1744: the decision is still pending.
            if (error.contains("-1743") || error.contains("-1744")) {
                if (!refusalWarned) {
                    LOGGER.warn("macOS refused Apple events to Spotify ({}); allow the launcher under System Settings"
                            + " > Privacy & Security > Automation > Spotify", error);
                    refusalWarned = true;
                }
                throw new AutomationRefused();
            }
            // -600: Spotify quit between the running check and the query.
            if (error.contains("-600")) {
                return "";
            }
            throw new IOException("Spotify AppleScript query failed: " + error);
        } finally {
            started.destroyForcibly();
            synchronized (this) {
                process = null;
            }
        }
    }

    /** The song in the script's output, or null when it is empty, stopped, or lacks a title or artist. */
    static MediaSession parse(String output, long nanos) throws IOException {
        if (Strings.isBlank(output)) {
            return null;
        }
        String[] fields = output.split("\u001f", -1);
        if (fields.length != 7) {
            throw new IOException("Spotify sent " + fields.length + " song fields instead of 7");
        }
        String state = Strings.strip(fields[0]);
        String title = Strings.strip(fields[2]);
        String artist = Strings.strip(fields[3]);
        if (title.isEmpty() || artist.isEmpty() || state.equals("stopped")) {
            return null;
        }
        double duration;
        double position;
        try {
            duration = Math.max(0, Long.parseLong(Strings.strip(fields[5])) / 1000.0);
            position = Math.max(0, Long.parseLong(Strings.strip(fields[6])) / 1000.0);
        } catch (NumberFormatException e) {
            throw new IOException("Spotify sent an invalid timeline: " + fields[5] + ", " + fields[6], e);
        }
        // Spotify versions differ in whether player position is in seconds or milliseconds; the script assumed
        // seconds, so a position a thousand times too large is the other kind.
        if (duration > 0 && position > duration * 10 && position / 1000 <= duration + 1) {
            position /= 1000;
        }
        if (duration > 0) {
            position = Math.min(duration, position);
        }
        try {
            return new MediaSession(Strings.strip(fields[1]), title, artist, Strings.strip(fields[4]), duration,
                    position, state.equals("playing"), nanos);
        } catch (IllegalArgumentException e) {
            throw new IOException("Spotify sent invalid song details", e);
        }
    }

    private static boolean spotifyInstalled() {
        String home = System.getProperty("user.home", "");
        return Files.isDirectory(Paths.get("/Applications/Spotify.app"))
                || !home.isEmpty() && Files.isDirectory(Paths.get(home, "Applications", "Spotify.app"));
    }

    private synchronized boolean isClosed() {
        return closed;
    }

    @Override
    public void close() {
        Process running;
        synchronized (this) {
            closed = true;
            running = process;
        }
        if (running != null) {
            running.destroyForcibly();
        }
    }

    private static final class AutomationRefused extends IOException {
        AutomationRefused() {
            super("Allow your launcher to control Spotify in System Settings > Privacy & Security > Automation");
        }
    }
}
