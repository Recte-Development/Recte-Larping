package cc.recte.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BundledImportsTest {
    @Test
    void copiesEveryListedFileAndKeepsTheUsersOwn(@TempDir Path folder) throws IOException {
        Path own = folder.resolve("crosshair/crosshair.png");
        Files.createDirectories(own.getParent());
        Files.write(own, "mine".getBytes(StandardCharsets.UTF_8));

        BundledImports.extract(folder);

        assertTrue(Files.size(folder.resolve("models/hats/dominus.bin")) > 0);
        assertTrue(Files.size(folder.resolve("knives/karambit.bin")) > 0);
        assertTrue(Files.size(folder.resolve("emotes/sad.json")) > 0);
        assertEquals("mine", new String(Files.readAllBytes(own), StandardCharsets.UTF_8));
    }
}
