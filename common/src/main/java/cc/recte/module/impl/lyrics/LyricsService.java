package cc.recte.module.impl.lyrics;

import cc.recte.Recte;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

/**
 * The lyrics worker the lyrics modules share: it reads the desktop player every 750 ms on its own thread, looks
 * each new song up on lrclib.net on a second thread, keeps the last 16 answers, and publishes a {@link Snapshot}
 * that the client thread reads. It starts with the first module that turns on and stops with the last.
 */
public final class LyricsService {
    private static final Logger LOGGER = LogManager.getLogger(Recte.NAME);
    private static final long POLL_MILLIS = 750;
    private static final int CACHE_SIZE = 16;
    private static final long MAX_RETRY_SECONDS = TimeUnit.DAYS.toSeconds(365);
    private static final long LOOKUP_SPACING_NANOS = TimeUnit.SECONDS.toNanos(1);
    private static LyricsService shared;

    private final PlayerFilter players;
    private final MediaSource source;
    private final LrclibClient client;
    private final Executor lookups;
    private final Runnable stopThreads;
    // Touched by the poll thread only.
    private final Map<String, Cached> cache = new LinkedHashMap<String, Cached>(CACHE_SIZE, 0.75f, true);
    private CompletableFuture<LyricsResult> pending;
    private String pendingKey;
    private long nextLookupAt;
    private volatile Snapshot snapshot;
    private volatile boolean closed;

    private LyricsService(PlayerFilter players, ScheduledExecutorService poller, ExecutorService lookups) {
        this(players, MediaSource.forCurrentOs(players), new LrclibClient(), lookups, () -> {
            poller.shutdownNow();
            lookups.shutdownNow();
        });
        poller.scheduleWithFixedDelay(this::poll, 0, POLL_MILLIS, TimeUnit.MILLISECONDS);
    }

    /** Polls only when {@link #poll} is called. */
    LyricsService(PlayerFilter players, MediaSource source, LrclibClient client, Executor lookups,
                  Runnable stopThreads) {
        this.players = players;
        this.source = source;
        this.client = client;
        this.lookups = lookups;
        this.stopThreads = stopThreads;
        nextLookupAt = System.nanoTime();
        snapshot = new Snapshot(null, null, "Looking for " + players.describe() + "...");
    }

    /** The shared worker, started if this is its first user; the user's player joins the wanted ones. */
    public static synchronized LyricsService acquire(Object user, MediaPlayer player) {
        if (shared == null) {
            PlayerFilter players = new PlayerFilter();
            players.set(user, player);
            shared = new LyricsService(players,
                    Executors.newSingleThreadScheduledExecutor(task -> daemon(task, "Recte lyrics")),
                    Executors.newSingleThreadExecutor(task -> daemon(task, "Recte lyrics lookup")));
        } else {
            shared.players.set(user, player);
        }
        return shared;
    }

    /** Stops the shared worker once its last user lets go. */
    public static synchronized void release(Object user) {
        if (shared != null && shared.players.remove(user) && shared.players.isEmpty()) {
            shared.close();
            shared = null;
        }
    }

    private static Thread daemon(Runnable task, String name) {
        Thread thread = new Thread(task, name);
        thread.setDaemon(true);
        return thread;
    }

    /** Changes the player a user of the worker wants. */
    public void setPlayer(Object user, MediaPlayer player) {
        players.set(user, player);
    }

    public Snapshot snapshot() {
        return snapshot;
    }

    void poll() {
        if (closed) {
            return;
        }
        try {
            long now = System.nanoTime();
            collectLookup(now);
            MediaSession session = source.read();
            if (closed) {
                return;
            }
            if (session == null) {
                publish(new Snapshot(null, null, "Play a song in " + players.describe()));
                return;
            }
            String key = session.key();
            Cached cached = cache.get(key);
            if (cached != null && cached.expired(now)) {
                cache.remove(key);
                cached = null;
            }
            if (cached == null && pending == null && now - nextLookupAt >= 0) {
                pendingKey = key;
                pending = CompletableFuture.supplyAsync(() -> lookUp(session), lookups);
                nextLookupAt = now + LOOKUP_SPACING_NANOS;
            }
            LyricsResult lyrics = cached == null ? null : cached.result;
            String status = lyrics == null ? "Looking up lyrics..." : lyrics.status();
            publish(new Snapshot(session, lyrics, session.isPlaying() ? status : "Paused: " + status));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException e) {
            if (!closed) {
                publish(new Snapshot(null, null, e.getMessage()));
            }
        } catch (RuntimeException e) {
            if (!closed) {
                if (!snapshot.status.equals("Lyrics unavailable")) {
                    LOGGER.warn("Lyrics poll failed", e);
                }
                publish(new Snapshot(null, null, "Lyrics unavailable"));
            }
        }
    }

    private LyricsResult lookUp(MediaSession session) {
        try {
            return client.fetch(session);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return LyricsResult.failed("Lyrics lookup interrupted", 30);
        }
    }

    /** Files a finished lookup; a throttled answer also holds back every lookup until it expires. */
    private void collectLookup(long now) throws InterruptedException {
        if (pending == null || !pending.isDone()) {
            return;
        }
        LyricsResult result;
        try {
            result = pending.get();
        } catch (ExecutionException e) {
            LOGGER.warn("Lyrics lookup failed", e.getCause());
            result = LyricsResult.failed("Lyrics lookup failed; retrying shortly", 30);
        }
        pending = null;
        long retrySeconds = Math.min(result.retryAfterSeconds(), MAX_RETRY_SECONDS);
        Cached cached;
        if (retrySeconds > 0) {
            long retryNanos = TimeUnit.SECONDS.toNanos(retrySeconds);
            // Up to a quarter more, so clients that were throttled together do not come back together.
            cached = new Cached(result, now + retryNanos + ThreadLocalRandom.current().nextLong(retryNanos / 4 + 1));
            if (result.isThrottled()) {
                nextLookupAt = cached.expiresAt;
            }
        } else {
            cached = new Cached(result);
        }
        cache.put(pendingKey, cached);
        if (cache.size() > CACHE_SIZE) {
            Iterator<String> eldest = cache.keySet().iterator();
            eldest.next();
            eldest.remove();
        }
    }

    private void publish(Snapshot next) {
        if (closed) {
            return;
        }
        if (!snapshot.status.equals(next.status)) {
            LOGGER.info("Lyrics: {}", next.status);
        }
        snapshot = next;
    }

    void close() {
        closed = true;
        stopThreads.run();
        if (pending != null) {
            pending.cancel(true);
        }
        source.close();
        snapshot = new Snapshot(null, null, "Lyrics stopped");
    }

    /** What the worker last saw: the song (or null), its lyrics (or null while looking them up), and a status line. */
    public static final class Snapshot {
        private final MediaSession playback;
        private final LyricsResult lyrics;
        private final String status;

        Snapshot(MediaSession playback, LyricsResult lyrics, String status) {
            this.playback = playback;
            this.lyrics = lyrics;
            this.status = status;
        }

        public MediaSession playback() {
            return playback;
        }

        public LyricsResult lyrics() {
            return lyrics;
        }

        public String status() {
            return status;
        }
    }

    private static final class Cached {
        final LyricsResult result;
        final boolean expires;
        final long expiresAt;

        Cached(LyricsResult result) {
            this.result = result;
            expires = false;
            expiresAt = 0;
        }

        Cached(LyricsResult result, long expiresAt) {
            this.result = result;
            expires = true;
            this.expiresAt = expiresAt;
        }

        boolean expired(long now) {
            return expires && now - expiresAt >= 0;
        }
    }
}
