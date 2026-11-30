package cc.recte.module.impl.cosmetic;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SkinFilesTest {
    @TempDir
    Path folder;

    @ParameterizedTest(name = "\"{0}\" -> {1}")
    @CsvSource({
            "steve.png, true",
            "a.png, true",
            "Alex.PNG, true",
            ".png, false",
            "steve.jpg, false",
            "steve.png.txt, false",
            "skins/steve.png, false",
            "skins\\steve.png, false",
    })
    void acceptsPlainPngFileNames(String name, boolean accepted) {
        assertEquals(accepted, SkinFiles.isFileName(name));
    }

    @Test
    void refusesControlCharactersAndNamesOver128Characters() {
        assertFalse(SkinFiles.isFileName("tab\t.png"));
        assertFalse(SkinFiles.isFileName("next\u0085line.png"));
        assertTrue(SkinFiles.isFileName(letters(124) + ".png"));
        assertFalse(SkinFiles.isFileName(letters(125) + ".png"));
    }

    @Test
    void listsPngFilesSortedIgnoringCaseWithoutCheckingTheirNamesFurther() throws IOException {
        for (String name : new String[]{"b.png", "A.PNG", "notes.txt", "c.Png", ".png", letters(125) + ".png"}) {
            Files.write(folder.resolve(name), new byte[]{1});
        }
        Files.createDirectory(folder.resolve("folder.png"));

        assertEquals(Arrays.asList(".png", "A.PNG", "b.png", "c.Png"), SkinFiles.list(folder));
    }

    @Test
    void listsAtMost256Files() throws IOException {
        for (int i = 0; i < 300; i++) {
            Files.write(folder.resolve(String.format("skin%03d.png", i)), new byte[]{1});
        }

        List<String> names = SkinFiles.list(folder);
        assertEquals(256, names.size());
        assertEquals("skin255.png", names.get(255));
    }

    @Test
    void listsNothingAndCreatesNothingWithoutTheFolder() throws IOException {
        Path missing = folder.resolve("skins");

        assertEquals(Collections.emptyList(), SkinFiles.list(missing));
        assertFalse(Files.exists(missing));
    }

    @Test
    void readsOnlyPngFileNamesInsideTheFolder() throws IOException {
        Path skins = Files.createDirectory(folder.resolve("skins"));
        Files.write(folder.resolve("outside.png"), new byte[]{1});
        Files.write(skins.resolve("steve.jpg"), new byte[]{1});
        Files.write(skins.resolve("steve.png"), new byte[]{7, 8});

        assertArrayEquals(new byte[]{7, 8}, SkinFiles.read(skins, "steve.png"));
        for (String name : new String[]{"../outside.png", "steve.jpg"}) {
            IOException refused = assertThrows(IOException.class, () -> SkinFiles.read(skins, name));
            assertEquals("Choose a PNG from the skins folder", refused.getMessage());
        }
    }

    @Test
    void readsOneBytePastTheSizeLimitAtMost() throws IOException {
        Files.write(folder.resolve("big.png"), new byte[SkinFiles.MAX_PNG_BYTES + 100]);

        assertEquals(SkinFiles.MAX_PNG_BYTES + 1, SkinFiles.read(folder, "big.png").length);
    }

    @Test
    void readAtMostStopsAtTheLimit() throws IOException {
        byte[] bytes = {1, 2, 3, 4, 5};

        assertArrayEquals(new byte[]{1, 2, 3}, SkinFiles.readAtMost(new ByteArrayInputStream(bytes), 3));
        assertArrayEquals(bytes, SkinFiles.readAtMost(new ByteArrayInputStream(bytes), 9));
    }

    @Test
    void acceptsModernAndLegacySkinHeaders() {
        assertDoesNotThrow(() -> SkinFiles.checkPng(png(64, 64, 33)));
        assertDoesNotThrow(() -> SkinFiles.checkPng(png(64, 32, SkinFiles.MAX_PNG_BYTES)));
    }

    @ParameterizedTest(name = "{0}x{1}")
    @CsvSource({"32, 32", "128, 128", "64, 48", "64, 128", "32, 64"})
    void refusesOtherSizes(int width, int height) {
        assertRefused("Skin must be 64x64 or legacy 64x32", png(width, height, 33));
    }

    @Test
    void refusesFilesUnder33BytesOrOver128KiB() {
        assertRefused("Skin must be a PNG of at most 128 KiB", png(64, 64, 32));
        assertRefused("Skin must be a PNG of at most 128 KiB", png(64, 64, SkinFiles.MAX_PNG_BYTES + 1));
    }

    @Test
    void refusesDataWithoutPngSignatureOrIhdrFirst() {
        byte[] signature = png(64, 64, 33);
        signature[1] = 'Q';
        byte[] length = png(64, 64, 33);
        length[11] = 12;
        byte[] chunk = png(64, 64, 33);
        chunk[12] = 'i';

        for (byte[] bytes : Arrays.asList(signature, length, chunk)) {
            assertRefused("Expected PNG", bytes);
        }
    }

    private static void assertRefused(String message, byte[] png) {
        assertEquals(message, assertThrows(IOException.class, () -> SkinFiles.checkPng(png)).getMessage());
    }

    /** A PNG signature and IHDR chunk for the size, padded with zeros to the length. */
    private static byte[] png(int width, int height, int length) {
        ByteBuffer png = ByteBuffer.allocate(Math.max(length, 24));
        png.putLong(0x89504E470D0A1A0AL).putInt(13).putInt(0x49484452).putInt(width).putInt(height);
        return Arrays.copyOf(png.array(), length);
    }

    private static String letters(int count) {
        char[] letters = new char[count];
        Arrays.fill(letters, 'a');
        return new String(letters);
    }
}
