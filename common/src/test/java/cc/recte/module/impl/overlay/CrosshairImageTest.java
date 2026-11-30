package cc.recte.module.impl.overlay;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CrosshairImageTest {
    @TempDir
    Path configDir;

    @Test
    void aMissingPictureSaysWhatToImportUntilItIsThere() throws IOException {
        CrosshairImage image = new CrosshairImage(configDir);

        assertNull(image.picture());
        assertEquals("Import config/recte/imported/crosshair/crosshair.png to use Tung Tung", image.problem());

        Path file = configDir.resolve(CrosshairImage.IMPORT_PATH);
        Files.createDirectories(file.getParent());
        Files.write(file, png(new BufferedImage(40, 20, BufferedImage.TYPE_INT_ARGB)));
        assertNull(image.picture(), "a file imported later is read only after reload");
        image.reload();
        assertNotNull(image.picture());
        assertNull(image.problem());
    }

    @Test
    void bigPicturesAreHalvedToAtMost512AndOversizedOnesRejected() throws IOException {
        CrosshairImage.Picture picture = CrosshairImage.decode(png(new BufferedImage(1100, 300, BufferedImage.TYPE_INT_ARGB)));
        assertEquals(275, picture.width);
        assertEquals(75, picture.height);

        IOException tooLarge = assertThrows(IOException.class,
                () -> CrosshairImage.decode(png(new BufferedImage(4097, 1, BufferedImage.TYPE_INT_ARGB))));
        assertEquals("4097x1 is too large; use at most 4096 pixels a side", tooLarge.getMessage());
    }

    @Test
    void onlyPngIsAccepted() throws IOException {
        ByteArrayOutputStream bmp = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB), "bmp", bmp);

        IOException notPng = assertThrows(IOException.class, () -> CrosshairImage.decode(bmp.toByteArray()));
        assertEquals("expected PNG, found bmp", notPng.getMessage());
        assertThrows(IOException.class, () -> CrosshairImage.decode(new byte[] {1, 2, 3}));
    }

    @Test
    void halvingWeighsColorByAlphaAndClearPixelsTakeANeighborsColor() throws IOException {
        // A 4x2 picture: one opaque red pixel in the left 2x2 block, the right block clear.
        BufferedImage source = new BufferedImage(4, 2, BufferedImage.TYPE_INT_ARGB);
        source.setRGB(0, 0, 0xFFFF0000);
        CrosshairImage.Picture picture = CrosshairImage.decode(png(source));

        CrosshairImage.Picture halved = CrosshairImage.downscale(picture, 1);

        // Halving stops once the shorter side is one pixel: the red block keeps a quarter of its alpha.
        assertEquals(2, halved.width);
        assertEquals(1, halved.height);
        assertEquals(0x40FF0000, halved.pixels[0]);
        assertEquals(0x00FF0000, halved.pixels[1], "the clear half took red from its neighbor");
        assertEquals(1, CrosshairImage.mipLevels(picture, 2));
        assertEquals(0xFF0000, picture.pixels[1] & 0xFFFFFF, "the clear neighbor took red, still clear");
        assertEquals(0, picture.pixels[1] >>> 24);
    }

    @Test
    void halvingsKeepTheLongerSideAtLeastTwiceTheTarget() {
        CrosshairImage.Picture picture = new CrosshairImage.Picture(512, 256, new int[512 * 256]);

        assertEquals(2, CrosshairImage.mipLevels(picture, 100));
        assertEquals(0, CrosshairImage.mipLevels(picture, 300));
    }

    @Test
    void radiusCountsTheCornersWhileTurning() {
        CrosshairImage.Picture square = new CrosshairImage.Picture(400, 400, new int[400 * 400]);

        assertEquals(8, CrosshairImage.radius(square, 7, false));
        assertEquals(11, CrosshairImage.radius(square, 7, true));
    }

    private static byte[] png(BufferedImage image) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }
}
