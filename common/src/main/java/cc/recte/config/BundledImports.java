package cc.recte.config;

import cc.recte.Recte;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Copies the hats, knives, sounds and emotes the jar ships under {@code assets/recte/imported/} into the imported
 * folder the modules read, so they work without a manual import. Files already there are left alone, so a user's own
 * replacements win.
 */
public final class BundledImports {
    private static final Logger LOGGER = LogManager.getLogger(BundledImports.class);
    private static final String ROOT = "/assets/recte/imported/";

    private BundledImports() {
    }

    public static void extract(Path importedFolder) {
        InputStream index = Recte.class.getResourceAsStream(ROOT + "index.txt");
        if (index == null) {
            return;
        }
        try (BufferedReader lines = new BufferedReader(new InputStreamReader(index, StandardCharsets.UTF_8))) {
            for (String path = lines.readLine(); path != null; path = lines.readLine()) {
                if (!path.isEmpty()) {
                    copy(path, importedFolder.resolve(path));
                }
            }
        } catch (IOException e) {
            LOGGER.error("Could not read the bundled import list", e);
        }
    }

    private static void copy(String path, Path target) {
        if (Files.exists(target)) {
            return;
        }
        try (InputStream in = Recte.class.getResourceAsStream(ROOT + path)) {
            if (in == null) {
                LOGGER.error("The bundled import list names {}, which the jar does not contain", path);
                return;
            }
            Files.createDirectories(target.getParent());
            Files.copy(in, target);
        } catch (IOException e) {
            LOGGER.error("Could not copy bundled {} to {}", path, target, e);
        }
    }
}
