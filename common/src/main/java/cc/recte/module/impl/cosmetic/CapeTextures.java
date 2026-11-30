package cc.recte.module.impl.cosmetic;

import cc.recte.Recte;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Cape textures, each loaded once through the version's texture downloader and cached on disk as
 * {@code <hash>.png}. A failed load deletes its cache file, since that file may be what failed to decode, and is
 * retried after {@link #RETRY_DELAY_NANOS}. Each version provides one through {@link cc.recte.platform.Services}.
 * Use from the client thread.
 *
 * @param <T> the version's handle for a registered texture
 */
public abstract class CapeTextures<T> {
    static final long RETRY_DELAY_NANOS = TimeUnit.SECONDS.toNanos(30);
    private static final Logger LOGGER = LogManager.getLogger(CapeTextures.class);

    private final Map<String, Load<T>> loads = new HashMap<String, Load<T>>();
    private final Map<String, Long> failedAt = new HashMap<String, Long>();
    private Path cacheDir;

    /** Caches under {@code config/recte/capes}, resolved on the first load. */
    protected CapeTextures() {
    }

    CapeTextures(Path cacheDir) {
        this.cacheDir = cacheDir;
    }

    /** The cape's texture, or null while it loads or waits for a retry. Starts the load on first use. */
    public final T get(CapeCatalog.Cape cape) {
        String hash = cape.hash();
        Load<T> load = loads.get(hash);
        if (load == null) {
            Long failed = failedAt.get(hash);
            if (failed != null && nanoTime() - failed < RETRY_DELAY_NANOS) {
                return null;
            }
            failedAt.remove(hash);
            if (cacheDir == null) {
                cacheDir = Recte.platform().configDir().resolve("capes");
            }
            load = start(cape, cacheDir.resolve(hash + ".png"));
            loads.put(hash, load);
        }
        T texture = load.texture();
        if (texture != null) {
            return texture;
        }
        Throwable failure = load.failure();
        if (failure != null) {
            loads.remove(hash);
            failedAt.put(hash, nanoTime());
            LOGGER.warn("Could not load the " + cape.label() + " cape from " + cape.url() + "; retrying in 30 seconds",
                    failure);
            deleteCache(cacheDir.resolve(hash + ".png"));
        }
        return null;
    }

    /** The cape's label once it shows, else what its load is doing; starts the load if it has not started. */
    public final String status(CapeCatalog.Cape cape) {
        if (get(cape) != null) {
            return cape.label();
        }
        return failedAt.containsKey(cape.hash()) ? "Could not load " + cape.label() + ". Retrying in 30 seconds"
                : "Loading " + cape.label() + "...";
    }

    /** Starts downloading the cape, or reading it from the cache file if that exists, and registers the texture. */
    protected abstract Load<T> start(CapeCatalog.Cape cape, Path cacheFile);

    long nanoTime() {
        return System.nanoTime();
    }

    private static void deleteCache(Path cacheFile) {
        try {
            Files.deleteIfExists(cacheFile);
        } catch (IOException e) {
            LOGGER.warn("Could not delete the cape cache file " + cacheFile, e);
        }
    }

    /** A load in progress. Polled from the client thread, so implementations publish results safely. */
    protected interface Load<T> {
        /** The registered texture once loaded, else null. */
        T texture();

        /** Why the load ended without a texture; null while it runs or after it succeeded. */
        Throwable failure();
    }
}
