package cc.recte.module.impl.misc;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MapArtImageTest {
    private static final int RED = 0xFFFF0000;
    private static final int GREEN = 0xFF00FF00;
    private static final int BLUE = 0xFF0000FF;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int SIZE = MapArtImage.SIZE;

    @TempDir
    Path folder;

    @Test
    void smallImagesScaleUpPixelForPixel() {
        int[] out = MapArtImage.cover(new int[] {RED, GREEN, BLUE, WHITE}, 2, 2);

        assertEquals(RED, out[0]);
        assertEquals(RED, out[63 * SIZE + 63]);
        assertEquals(GREEN, out[64]);
        assertEquals(BLUE, out[127 * SIZE]);
        assertEquals(WHITE, out[SIZE * SIZE - 1]);
    }

    @Test
    void wideImagesAreCroppedToTheirMiddle() {
        int[] out = MapArtImage.cover(new int[] {RED, GREEN, BLUE, WHITE}, 4, 1);

        assertEquals(GREEN, out[0]);
        assertEquals(BLUE, out[SIZE - 1]);
    }

    @Test
    void transparentPixelsDoNotDarkenTheAverage() {
        int[] source = new int[SIZE * 2 * SIZE * 2];
        for (int i = 0; i < source.length; i++) {
            source[i] = (i / (SIZE * 2) + i) % 2 == 0 ? WHITE : 0;
        }
        int[] out = MapArtImage.cover(source, SIZE * 2, SIZE * 2);

        assertEquals(0x80FFFFFF, out[0]);
    }

    @Test
    void mapColorsSnapToTheNearestColorAndDropFaintPixels() {
        int[] pixels = new int[SIZE * SIZE];
        pixels[0] = 0xFFE01010;
        pixels[1] = 0xFF1010E0;
        pixels[2] = 0x60FF0000;
        int[] out = MapArtImage.quantize(pixels, new int[] {0xFF0000, 0x0000FF}, false);

        assertEquals(RED, out[0]);
        assertEquals(BLUE, out[1]);
        assertEquals(0, out[2]);
    }

    @Test
    void ditheringMixesColorsToShowTheShadesBetweenThem() {
        int[] pixels = new int[SIZE * SIZE];
        Arrays.fill(pixels, 0xFF808080);
        int[] palette = {0x000000, 0xFFFFFF};

        assertEquals(0, countOf(MapArtImage.quantize(pixels, palette, false), 0xFF000000));
        int black = countOf(MapArtImage.quantize(pixels, palette, true), 0xFF000000);
        assertTrue(Math.abs(black - SIZE * SIZE / 2) < SIZE * SIZE / 20, black + " black pixels");
    }

    @Test
    void premultipliesForBlendingThatExpectsIt() {
        assertEquals(0x80800000, MapArtImage.premultiplied(new int[] {0x80FF0000})[0]);
        assertEquals(0, MapArtImage.premultiplied(new int[] {0x00FFFFFF})[0]);
    }

    @Test
    void loadsAnImageFile() throws IOException {
        BufferedImage image = new BufferedImage(300, 200, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 200; y++) {
            for (int x = 0; x < 300; x++) {
                image.setRGB(x, y, x < 150 ? RED : BLUE);
            }
        }
        Path file = folder.resolve("7.png");
        ImageIO.write(image, "png", file.toFile());

        int[] out = MapArtImage.load(file, null, false);

        assertEquals(SIZE * SIZE, out.length);
        assertEquals(RED, out[0]);
        assertEquals(BLUE, out[SIZE - 1]);
    }

    @Test
    void namesWhatIsWrongWithAFileThatIsNotAnImage() throws IOException {
        Path file = folder.resolve("8.png");
        Files.write(file, "not an image".getBytes(StandardCharsets.UTF_8));

        IOException error = assertThrows(IOException.class, () -> MapArtImage.load(file, null, false));
        assertEquals("the file is not a PNG, JPEG, BMP or GIF image", error.getMessage());
    }

    private static int countOf(int[] pixels, int color) {
        int count = 0;
        for (int pixel : pixels) {
            if (pixel == color) {
                count++;
            }
        }
        return count;
    }
}
