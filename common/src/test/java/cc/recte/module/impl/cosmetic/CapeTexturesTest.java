package cc.recte.module.impl.cosmetic;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CapeTexturesTest {
    private static final CapeCatalog.Cape MINECON_2011 = CapeCatalog.byName("MineCon 2011");
    private static final CapeCatalog.Cape MIGRATOR = CapeCatalog.byName("Migrator");

    @TempDir
    Path cacheDir;

    @Test
    void startsOneLoadAndReturnsItsTextureOnceLoaded() {
        FakeTextures textures = new FakeTextures(cacheDir);

        assertNull(textures.get(MINECON_2011));
        assertNull(textures.get(MINECON_2011));
        textures.loads.get(0).texture = "minecon-2011";

        assertEquals("minecon-2011", textures.get(MINECON_2011));
        assertEquals(1, textures.loads.size());
        assertEquals(cacheDir.resolve(MINECON_2011.hash() + ".png"), textures.loads.get(0).cacheFile);
    }

    @Test
    void failedLoadDeletesItsCacheAndRetriesAfterThirtySeconds() throws IOException {
        FakeTextures textures = new FakeTextures(cacheDir);
        Path cacheFile = cacheDir.resolve(MINECON_2011.hash() + ".png");
        Files.write(cacheFile, new byte[] {1, 2, 3});

        textures.get(MINECON_2011);
        textures.loads.get(0).failure = new IOException("HTTP 404");
        assertNull(textures.get(MINECON_2011));
        assertFalse(Files.exists(cacheFile));

        textures.now += CapeTextures.RETRY_DELAY_NANOS - 1;
        assertNull(textures.get(MINECON_2011));
        assertEquals(1, textures.loads.size());

        textures.now += 1;
        assertNull(textures.get(MINECON_2011));
        assertEquals(2, textures.loads.size());
        textures.loads.get(1).texture = "minecon-2011";
        assertEquals("minecon-2011", textures.get(MINECON_2011));
    }

    @Test
    void theStatusFollowsTheLoad() {
        FakeTextures textures = new FakeTextures(cacheDir);
        CapeCatalog.Cape followers = CapeCatalog.byName("Followers");

        assertEquals("Loading Follower's...", textures.status(followers));
        textures.loads.get(0).failure = new IOException("HTTP 503");
        assertEquals("Could not load Follower's. Retrying in 30 seconds", textures.status(followers));
        textures.now += CapeTextures.RETRY_DELAY_NANOS;
        textures.status(followers);
        textures.loads.get(1).texture = "followers";
        assertEquals("Follower's", textures.status(followers));
    }

    @Test
    void capesLoadIndependently() {
        FakeTextures textures = new FakeTextures(cacheDir);

        textures.get(MINECON_2011);
        textures.get(MIGRATOR);
        textures.loads.get(0).failure = new IOException("timed out");
        textures.loads.get(1).texture = "migrator";

        assertNull(textures.get(MINECON_2011));
        assertEquals("migrator", textures.get(MIGRATOR));
        assertTrue(textures.loads.get(0).cacheFile.endsWith(MINECON_2011.hash() + ".png"));
    }

    private static final class FakeTextures extends CapeTextures<String> {
        final List<FakeLoad> loads = new ArrayList<FakeLoad>();
        long now = 1000;

        FakeTextures(Path cacheDir) {
            super(cacheDir);
        }

        @Override
        protected Load<String> start(CapeCatalog.Cape cape, Path cacheFile) {
            FakeLoad load = new FakeLoad(cacheFile);
            loads.add(load);
            return load;
        }

        @Override
        long nanoTime() {
            return now;
        }
    }

    private static final class FakeLoad implements CapeTextures.Load<String> {
        final Path cacheFile;
        String texture;
        Throwable failure;

        FakeLoad(Path cacheFile) {
            this.cacheFile = cacheFile;
        }

        @Override
        public String texture() {
            return texture;
        }

        @Override
        public Throwable failure() {
            return failure;
        }
    }
}
