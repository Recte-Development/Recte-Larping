package cc.recte.module.impl.cosmetic;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ImportedFileTest {
    @TempDir
    Path root;

    private final FakeClock clock = new FakeClock();

    @Test
    void anImportShowsUpAtTheNextCheck() throws IOException {
        ImportedFile horns = new ImportedFile(root, "models/hats/horns.bin", clock);
        assertFalse(horns.isPresent());

        Files.createDirectories(root.resolve("models/hats"));
        Files.write(root.resolve("models/hats/horns.bin"), new byte[] {1, 2});
        clock.now += ImportedFile.RECHECK_NANOS - 1;
        assertFalse(horns.isPresent());

        clock.now += 1;
        assertTrue(horns.isPresent());
        assertArrayEquals(new byte[] {1, 2}, horns.read());
    }

    @Test
    void aFolderWithTheNameDoesNotCount() throws IOException {
        Files.createDirectories(root.resolve("knives/bayonet.bin"));

        assertFalse(new ImportedFile(root, "knives/bayonet.bin", clock).isPresent());
    }

    @Test
    void namesItsLocationUnderTheGameFolder() {
        assertEquals("config/recte/imported/knives/bayonet.bin",
                new ImportedFile(root, "knives/bayonet.bin", clock).location());
    }

    private static final class FakeClock extends ImportedFile.Clock {
        long now = 5_000;

        @Override
        long nanoTime() {
            return now;
        }
    }
}
