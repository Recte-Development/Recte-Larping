package cc.recte.module.impl.anim;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import javax.imageio.ImageIO;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class ImportedEmoteTest {
    private static final String EMOTE = "{\"version\":3,\"emote\":{\"isLoop\":true,\"returnTick\":0,\"endTick\":198,"
            + "\"degrees\":false,\"moves\":[{\"tick\":0,\"easing\":\"LINEAR\",\"head\":{\"pitch\":0.5}}]}}";

    @TempDir
    Path config;

    private EmoteCatalog.Emote sad() {
        EmoteCatalog.Emote sad = EmoteCatalog.byName("Sad");
        assertNotNull(sad);
        return sad;
    }

    private void write(String path, byte[] bytes) throws IOException {
        Path file = config.resolve(path);
        Files.createDirectories(file.getParent());
        Files.write(file, bytes);
    }

    private void writeIcon() throws IOException {
        Path file = config.resolve(sad().importedIcon());
        Files.createDirectories(file.getParent());
        ImageIO.write(new BufferedImage(4, 4, BufferedImage.TYPE_INT_ARGB), "png", file.toFile());
    }

    @Test
    void namesTheFilesItNeedsUnderTheConfigFolder() throws IOException {
        assertEquals("imported/emotes/sad.json", sad().importedAnimation());
        assertEquals("imported/textures/gui/emotes/sad.png", sad().importedIcon());
        assertEquals("needs imported/emotes/sad.json", sad().problem(config));

        write(sad().importedAnimation(), EMOTE.getBytes(StandardCharsets.UTF_8));
        assertEquals("needs imported/textures/gui/emotes/sad.png", sad().problem(config));
        assertNull(sad().animation(config));
    }

    @Test
    void playsOnceBothFilesAreThere() throws IOException {
        write(sad().importedAnimation(), EMOTE.getBytes(StandardCharsets.UTF_8));
        writeIcon();

        assertNull(sad().problem(config));
        EmoteAnimation animation = sad().animation(config);
        assertNotNull(animation);
        assertEquals(0f, animation.loopProgress(0, 0f), 0f);
    }

    @Test
    void saysWhenTheImportIsUnreadableAndRetriesOnceItChanges() throws IOException {
        write(sad().importedAnimation(), "{\"not\":\"an emote\"}".getBytes(StandardCharsets.UTF_8));
        writeIcon();

        assertNull(sad().animation(config));
        assertEquals("could not read imported/emotes/sad.json", sad().problem(config));

        Path file = config.resolve(sad().importedAnimation());
        Files.write(file, EMOTE.getBytes(StandardCharsets.UTF_8));
        Files.setLastModifiedTime(file, FileTime.fromMillis(Files.getLastModifiedTime(file).toMillis() + 5000));
        assertNull(sad().problem(config));
        assertNotNull(sad().animation(config));
    }

    @Test
    void bundledEmotesNeedNothing() {
        assertNull(EmoteCatalog.byName("Floss").problem(config));
    }
}
