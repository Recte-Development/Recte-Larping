package cc.recte.module.impl;

import cc.recte.platform.Texture;
import cc.recte.platform.Textures;
import cc.recte.setting.ActionSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.Setting;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MenuBackgroundTest {
    @TempDir
    Path folder;

    @ParameterizedTest(name = "\"{0}\" -> {1}")
    @CsvSource({
            "sunset.png, true",
            "a.png, true",
            "Photo.JPEG, true",
            "night.Jpg, true",
            "x.pn, false",
            "image.gif, false",
            ".hidden.png, false",
            "a/b.png, false",
            "c\\d.png, false",
    })
    void acceptsOnlyPlainImageFileNames(String name, boolean accepted) {
        assertEquals(accepted, MenuBackground.isImageName(name));
    }

    @Test
    void rejectsControlCharactersAndOverlongNames() {
        assertEquals(false, MenuBackground.isImageName("tab\t.png"));
        char[] longName = new char[124];
        Arrays.fill(longName, 'a');
        assertEquals(true, MenuBackground.isImageName(new String(longName) + ".png"));
        assertEquals(false, MenuBackground.isImageName(new String(longName) + "a.png"));
    }

    @Test
    void listsImageFilesSortedIgnoringCase() throws IOException {
        for (String name : new String[]{"b.png", "A.jpg", "notes.txt", ".dot.png", "c.jpeg"}) {
            Files.write(folder.resolve(name), new byte[]{1});
        }
        Files.createDirectory(folder.resolve("folder.png"));

        assertEquals(Arrays.asList("A.jpg", "b.png", "c.jpeg"), MenuBackground.listImages(folder));
    }

    @Test
    void listsAtMost256Images() throws IOException {
        for (int i = 0; i < 300; i++) {
            Files.write(folder.resolve(String.format("img%03d.png", i)), new byte[]{1});
        }

        List<String> images = MenuBackground.listImages(folder);
        assertEquals(256, images.size());
        assertEquals("img255.png", images.get(255));
    }

    @Test
    void offersNoneAndTheImagesFoundAtStart() throws IOException {
        Files.write(folder.resolve("sky.png"), new byte[]{1});
        MenuBackground module = new MenuBackground(folder);

        ModeSetting image = (ModeSetting) setting(module, "Image");
        assertEquals(Arrays.asList(MenuBackground.NONE, "sky.png"), image.options());
        assertEquals(MenuBackground.NONE, image.get());
    }

    @Test
    void refreshOffersNewImagesAndDropsAChosenImageThatIsGone() throws IOException {
        MenuBackground module = new MenuBackground(folder);
        ModeSetting image = (ModeSetting) setting(module, "Image");
        ActionSetting refresh = (ActionSetting) setting(module, "Refresh images");
        assertEquals(Collections.singletonList(MenuBackground.NONE), image.options());

        Files.write(folder.resolve("sky.png"), new byte[]{1});
        refresh.run();
        assertEquals(Arrays.asList(MenuBackground.NONE, "sky.png"), image.options());
        image.set("sky.png");

        Files.delete(folder.resolve("sky.png"));
        refresh.run();
        assertEquals(Collections.singletonList(MenuBackground.NONE), image.options());
        assertEquals(MenuBackground.NONE, image.get());
    }

    @Test
    void theStatusLineSaysWhatToDoNext() throws IOException {
        MenuBackground module = new MenuBackground(folder);
        assertEquals("Standard menu background", lastLine(module.status()));

        module.setEnabled(true);
        assertEquals("Add a PNG or JPG to the backgrounds folder", lastLine(module.status()));

        Files.write(folder.resolve("sky.png"), new byte[]{1});
        ((ActionSetting) setting(module, "Refresh images")).run();
        assertEquals("Choose an image", lastLine(module.status()));

        ((ModeSetting) setting(module, "Image")).set("sky.png");
        assertEquals("Loading sky.png", lastLine(module.status()));
    }

    private static String lastLine(String status) {
        return status.substring(status.lastIndexOf('\n') + 1);
    }

    @Test
    void createsTheFolderWhenItIsMissing() {
        Path missing = folder.resolve("backgrounds");
        new MenuBackground(missing);

        assertTrue(Files.isDirectory(missing));
    }

    @Test
    void aFailedUploadIsRecordedInsteadOfCrashingAndIsNotRetriedAtOnce() throws IOException, InterruptedException {
        ImageIO.write(new BufferedImage(4, 4, BufferedImage.TYPE_INT_ARGB), "png", folder.resolve("wall.png").toFile());
        MenuBackground module = new MenuBackground(folder);
        ((ModeSetting) setting(module, "Image")).set("wall.png");
        module.setEnabled(true);
        RefusingTextures textures = new RefusingTextures();

        long deadline = System.nanoTime() + 5_000_000_000L;
        while (textures.creates == 0 && System.nanoTime() < deadline) {
            assertFalse(module.draw(null, textures, 320, 180, true));
            Thread.sleep(5);
        }
        for (int frame = 0; frame < 50; frame++) {
            assertFalse(module.draw(null, textures, 320, 180, true));
        }

        assertEquals(1, textures.creates);
        assertEquals("Could not upload wall.png", lastLine(module.status()));
    }

    /** Refuses every upload, as a platform does for an image over the GPU's texture limit. */
    private static final class RefusingTextures implements Textures {
        int creates;

        @Override
        public Texture get(String path) {
            throw new AssertionError("Menu Background loads no bundled textures");
        }

        @Override
        public Texture create(int width, int height, int[] argb) {
            creates++;
            throw new IllegalArgumentException("Texture of " + width + "x" + height + " exceeds the GPU's limit");
        }

        @Override
        public void release(Texture texture) {
            throw new AssertionError("Nothing was created to release");
        }
    }

    private static Setting<?> setting(MenuBackground module, String name) {
        for (Setting<?> setting : module.settings()) {
            if (setting.name().equals(name)) {
                return setting;
            }
        }
        throw new AssertionError("No setting " + name);
    }

    @Test
    void decodesAPngToArgbPixels() throws IOException {
        BufferedImage picture = new BufferedImage(3, 2, BufferedImage.TYPE_INT_ARGB);
        int[] pixels = {0xFFFF0000, 0xFF00FF00, 0xFF0000FF, 0x80FFFFFF, 0xFF000000, 0x00000000};
        picture.setRGB(0, 0, 3, 2, pixels, 0, 3);
        ImageIO.write(picture, "png", folder.resolve("tiny.png").toFile());

        MenuBackground.Decoded decoded = MenuBackground.decode(folder, "tiny.png");

        assertEquals(3, decoded.width);
        assertEquals(2, decoded.height);
        assertArrayEquals(pixels, decoded.argb);
    }

    @Test
    void refusesFilesThatAreNotPngOrJpeg() throws IOException {
        Files.write(folder.resolve("fake.png"), "not an image".getBytes(StandardCharsets.US_ASCII));

        IOException error = assertThrows(IOException.class, () -> MenuBackground.decode(folder, "fake.png"));
        assertTrue(error.getMessage().contains("not a PNG or JPEG"), error.getMessage());
    }

    @Test
    void refusesImagesWiderThan8192Pixels() throws IOException {
        ImageIO.write(new BufferedImage(8193, 1, BufferedImage.TYPE_INT_RGB), "png", folder.resolve("wide.png").toFile());

        IOException error = assertThrows(IOException.class, () -> MenuBackground.decode(folder, "wide.png"));
        assertTrue(error.getMessage().contains("8193x1"), error.getMessage());
    }

    @Test
    void refusesNamesThatLeaveTheFolder() {
        assertThrows(IOException.class, () -> MenuBackground.decode(folder.resolve("inner"), "../x.png"));
    }

    @Test
    void fillCoversTheScreenAndCropsTheLongSideEvenly() {
        MenuBackground.Placement place = MenuBackground.Placement.of(MenuBackground.FILL, 200, 100, 100, 100);

        assertEquals(0f, place.x, 0f);
        assertEquals(100f, place.width, 0f);
        assertEquals(0.25f, place.u0, 1e-6f);
        assertEquals(0.75f, place.u1, 1e-6f);
        assertEquals(0f, place.v0, 1e-6f);
        assertEquals(1f, place.v1, 1e-6f);
    }

    @Test
    void fitShowsTheWholeImageCentered() {
        MenuBackground.Placement place = MenuBackground.Placement.of(MenuBackground.FIT, 200, 100, 100, 100);

        assertEquals(0f, place.x, 1e-6f);
        assertEquals(25f, place.y, 1e-6f);
        assertEquals(100f, place.width, 1e-6f);
        assertEquals(50f, place.height, 1e-6f);
        assertEquals(1f, place.u1, 0f);
    }

    @Test
    void stretchIgnoresTheImageShape() {
        MenuBackground.Placement place = MenuBackground.Placement.of(MenuBackground.STRETCH, 200, 100, 300, 50);

        assertEquals(300f, place.width, 0f);
        assertEquals(50f, place.height, 0f);
        assertEquals(0f, place.u0, 0f);
        assertEquals(1f, place.v1, 0f);
    }
}
