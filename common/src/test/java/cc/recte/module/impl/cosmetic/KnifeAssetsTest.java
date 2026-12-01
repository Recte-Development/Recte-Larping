package cc.recte.module.impl.cosmetic;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KnifeAssetsTest {
    private static final String FOLDER = "config/recte/imported/knives/";

    @TempDir
    Path root;

    private final FakeClock clock = new FakeClock();
    private final RecordingGame game = new RecordingGame();

    @Test
    void shippedModelsLoadWithoutImports() {
        KnifeAssets assets = new KnifeAssets(root, clock);

        KnifeMesh watch = assets.mesh(KnifeModel.LUXURY_WATCH, false, game);
        KnifeMesh slimWatch = assets.mesh(KnifeModel.LUXURY_WATCH, true, game);

        assertEquals(16792 + 8704, watch.vertexCount());
        assertEquals(15752 + 8704, slimWatch.vertexCount());
        assertNotNull(assets.mesh(KnifeModel.LEDGER_NANO_S, false, game));
        assertNotNull(assets.mesh(KnifeModel.PURPLE_SILICONE, true, game));
        assertEquals("1024x1024", game.uploads.get("dynamic/knife_dress_watch"));
        assertEquals("1032x1044", game.uploads.get("dynamic/knife_ledger_nano_s"));
        assertEquals("128x192", game.uploads.get("dynamic/knife_purple_silicone"));
        assertEquals("", assets.status(KnifeModel.LUXURY_WATCH));
        assertEquals("Pink Silicone", assets.label(KnifeModel.PURPLE_SILICONE));
    }

    @Test
    void aKnifeWaitsForItsImportsAndNamesEachFile() {
        KnifeAssets assets = new KnifeAssets(root, clock);

        assertNull(assets.mesh(KnifeModel.BAYONET, false, game));
        assertTrue(game.uploads.isEmpty(), "nothing is drawn in its place");
        assertEquals("Bayonet (not imported)", assets.label(KnifeModel.BAYONET));
        assertEquals("Import these files from the reference's knives folder to draw the Bayonet: "
                + FOLDER + "bayonet.bin, " + FOLDER + "bayonet.png, " + FOLDER + "galaxy_clouds.png, "
                + FOLDER + "galaxy_glow.png, " + FOLDER + "galaxy_stars.png", assets.status(KnifeModel.BAYONET));
    }

    @Test
    void anImportShowsUpWhileTheGameRuns() throws IOException {
        KnifeAssets assets = new KnifeAssets(root, clock);
        assertNull(assets.mesh(KnifeModel.KARAMBIT, false, game));

        importKnife("karambit");
        importGalaxy();
        clock.now += ImportedFile.RECHECK_NANOS;

        assertEquals("Karambit", assets.label(KnifeModel.KARAMBIT));
        assertEquals("", assets.status(KnifeModel.KARAMBIT));
        KnifeMesh karambit = assets.mesh(KnifeModel.KARAMBIT, false, game);
        assertNotNull(karambit);
        assertSame(karambit, assets.mesh(KnifeModel.KARAMBIT, true, game));
        assertEquals(Arrays.asList("dynamic/knife_galaxy_clouds", "dynamic/knife_galaxy_glow",
                "dynamic/knife_galaxy_stars", "dynamic/knife_karambit"), Arrays.asList(game.uploads.keySet()
                .toArray(new String[0])));
        assertTrue(assets.isLoaded(KnifeModel.KARAMBIT));
    }

    @Test
    void aBrokenFileKeepsTheVanillaSwordAndSaysWhy() throws IOException {
        importKnife("stiletto");
        importGalaxy();
        Files.write(root.resolve("knives/stiletto.bin"), new byte[] {'N', 'O', 'P', 'E', 0, 0, 0, 2, '{', '}'});
        KnifeAssets assets = new KnifeAssets(root, clock);

        assertNull(assets.mesh(KnifeModel.STILETTO, false, game));
        assertEquals("The Stiletto could not be loaded, so swords stay vanilla. " + FOLDER
                + "stiletto.bin: Invalid knife mesh header", assets.status(KnifeModel.STILETTO));
        assertEquals("Stiletto", assets.label(KnifeModel.STILETTO));

        importKnife("stiletto");
        assertNull(assets.mesh(KnifeModel.STILETTO, false, game), "not tried again until a retry");
        assets.retry();
        assertNotNull(assets.mesh(KnifeModel.STILETTO, false, game));
    }

    @Test
    void aBrokenFinishTextureKeepsEveryKnifeVanillaButNotTheNoveltyModels() throws IOException {
        importKnife("butterfly");
        importKnife("bayonet");
        importGalaxy();
        Files.write(root.resolve("knives/galaxy_glow.png"), new byte[] {1, 2, 3});
        KnifeAssets assets = new KnifeAssets(root, clock);

        assertNull(assets.mesh(KnifeModel.BUTTERFLY, false, game));
        assertNull(assets.mesh(KnifeModel.BAYONET, false, game));
        assertEquals("The Bayonet could not be loaded, so swords stay vanilla. " + FOLDER
                + "galaxy_glow.png: not an image", assets.status(KnifeModel.BAYONET));
        assertNotNull(assets.mesh(KnifeModel.LEDGER_NANO_S, false, game));
    }

    private void importKnife(String id) throws IOException {
        Files.createDirectories(root.resolve("knives"));
        Files.write(root.resolve("knives/" + id + ".bin"), Knm1.file(Knm1.header(3, 0.6f, "body", "blade")));
        writePng(root.resolve("knives/" + id + ".png"));
    }

    private void importGalaxy() throws IOException {
        for (String layer : KnifeFinish.LAYERS) {
            writePng(root.resolve("knives/" + layer + ".png"));
        }
    }

    private static void writePng(Path file) throws IOException {
        BufferedImage image = new BufferedImage(4, 2, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(1, 1, 0xFF808080);
        ImageIO.write(image, "png", file.toFile());
    }

    private static final class FakeClock extends ImportedFile.Clock {
        long now = 1_000;

        @Override
        long nanoTime() {
            return now;
        }
    }

    /** Records the texture names and sizes handed over, in order. */
    private static final class RecordingGame implements KnifeGame {
        final Map<String, String> uploads = new LinkedHashMap<String, String>();

        @Override
        public boolean inWorld() {
            return true;
        }

        @Override
        public boolean paused() {
            return false;
        }

        @Override
        public int selectedSlot() {
            return 0;
        }

        @Override
        public HeldItem held(int hand) {
            return HeldItem.EMPTY;
        }

        @Override
        public int swingingHand() {
            return NO_HAND;
        }

        @Override
        public boolean usingItem() {
            return false;
        }

        @Override
        public void upload(String name, int width, int height, int[] argb) {
            assertEquals(width * height, argb.length);
            uploads.put(name, width + "x" + height);
        }
    }
}
