package cc.recte.module.impl.overlay;

import cc.recte.platform.Renderer;
import cc.recte.platform.Texture;
import cc.recte.platform.Textures;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Iterator;

/**
 * The image style's picture. The reference's own picture may not be redistributed, so it is read from the user's
 * import folder; while it is missing or unreadable, {@link #problem} says why.
 */
public final class CrosshairImage {
    /** Under the config folder, mirroring the picture's path in the reference's assets. */
    public static final String IMPORT_PATH = "imported/crosshair/crosshair.png";
    private static final long MAX_FILE_BYTES = 16L * 1024 * 1024;
    private static final int MAX_SOURCE_SIZE = 4096;
    /** Pictures are kept at most this large; textures are halvings of them. */
    static final int MAX_TEXTURE_SIZE = 512;

    private final Path file;
    private boolean loaded;
    private Picture picture;
    private String problem;

    public CrosshairImage(Path configDir) {
        file = configDir.resolve(IMPORT_PATH);
    }

    /** Reads the file on first use; null while it is missing or unreadable. */
    public Picture picture() {
        if (!loaded) {
            loaded = true;
            load();
        }
        return picture;
    }

    /** Why {@link #picture} is null; null while there is a picture or nothing was read yet. */
    public String problem() {
        return problem;
    }

    /** Reads the file again on next use, so a picture imported while the game runs shows up. */
    public void reload() {
        loaded = false;
        picture = null;
        problem = null;
    }

    private void load() {
        try {
            if (Files.size(file) > MAX_FILE_BYTES) {
                problem = "config/recte/" + IMPORT_PATH + " is larger than 16 MB";
                return;
            }
            picture = decode(Files.readAllBytes(file));
        } catch (NoSuchFileException e) {
            problem = "Import config/recte/" + IMPORT_PATH + " to use Tung Tung";
        } catch (IOException e) {
            problem = "config/recte/" + IMPORT_PATH + " could not be read: " + e.getMessage();
        }
    }

    /** A PNG at most 4096 pixels a side, halved until it is at most 512, with color bled into its clear pixels. */
    static Picture decode(byte[] png) throws IOException {
        BufferedImage image;
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(png))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) {
                throw new IOException("not an image");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(in);
                if (!reader.getFormatName().equalsIgnoreCase("png")) {
                    throw new IOException("expected PNG, found " + reader.getFormatName());
                }
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width > MAX_SOURCE_SIZE || height > MAX_SOURCE_SIZE) {
                    throw new IOException(width + "x" + height + " is too large; use at most 4096 pixels a side");
                }
                image = reader.read(0);
            } finally {
                reader.dispose();
            }
        }
        int width = image.getWidth();
        int height = image.getHeight();
        Picture picture = new Picture(width, height, image.getRGB(0, 0, width, height, null, 0, width));
        while (Math.max(picture.width, picture.height) > MAX_TEXTURE_SIZE) {
            picture = halve(picture);
        }
        return bleedColor(picture);
    }

    /** Halvings that keep the picture's longer side at least twice the target size. */
    static int mipLevels(Picture picture, int targetSize) {
        int levels = 0;
        int longer = Math.max(picture.width, picture.height);
        int shorter = Math.min(picture.width, picture.height);
        while (longer >= targetSize * 2 && shorter > 1) {
            levels++;
            longer = Math.max(1, longer / 2);
            shorter = Math.max(1, shorter / 2);
        }
        return levels;
    }

    static Picture downscale(Picture picture, int targetSize) {
        Picture result = picture;
        for (int level = mipLevels(picture, targetSize); level > 0; level--) {
            result = halve(result);
        }
        return result == picture ? picture : bleedColor(result);
    }

    /** Averages 2 by 2 blocks, weighting color by alpha so clear pixels do not darken edges. */
    private static Picture halve(Picture picture) {
        int width = Math.max(1, picture.width / 2);
        int height = Math.max(1, picture.height / 2);
        int[] pixels = new int[width * height];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                long alpha = 0;
                long red = 0;
                long green = 0;
                long blue = 0;
                for (int dy = 0; dy < 2; dy++) {
                    for (int dx = 0; dx < 2; dx++) {
                        int sourceY = Math.min(2 * y + dy, picture.height - 1);
                        int sourceX = Math.min(2 * x + dx, picture.width - 1);
                        int argb = picture.pixels[sourceY * picture.width + sourceX];
                        int a = argb >>> 24;
                        alpha += a;
                        red += (argb >> 16 & 0xFF) * a;
                        green += (argb >> 8 & 0xFF) * a;
                        blue += (argb & 0xFF) * a;
                    }
                }
                pixels[y * width + x] = alpha == 0 ? 0 : (int) Math.round(alpha / 4.0) << 24
                        | (int) (red / alpha) << 16 | (int) (green / alpha) << 8 | (int) (blue / alpha);
            }
        }
        return new Picture(width, height, pixels);
    }

    /** Gives each clear pixel the color of an opaque neighbor, so filtering at edges does not pull in black. */
    private static Picture bleedColor(Picture picture) {
        int[] pixels = picture.pixels.clone();
        int[][] neighbors = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
        for (int y = 0; y < picture.height; y++) {
            for (int x = 0; x < picture.width; x++) {
                if (picture.pixels[y * picture.width + x] >>> 24 != 0) {
                    continue;
                }
                for (int[] step : neighbors) {
                    int neighborX = x + step[0];
                    int neighborY = y + step[1];
                    if (neighborX < 0 || neighborY < 0 || neighborX >= picture.width || neighborY >= picture.height) {
                        continue;
                    }
                    int neighbor = picture.pixels[neighborY * picture.width + neighborX];
                    if (neighbor >>> 24 != 0) {
                        pixels[y * picture.width + x] = neighbor & 0xFFFFFF;
                        break;
                    }
                }
            }
        }
        return new Picture(picture.width, picture.height, pixels);
    }

    /** GUI pixels from the center to past the drawn picture's edge, at a size; corners count while it turns. */
    public static int radius(Picture picture, int size, boolean turning) {
        double scale = 2.0 * size / Math.max(picture.width, picture.height);
        double reach = turning ? Math.hypot(picture.width, picture.height) * scale / 2 : size;
        return (int) Math.ceil(reach + 1);
    }

    /** Row-major ARGB pixels, not premultiplied. */
    public static final class Picture {
        final int width;
        final int height;
        final int[] pixels;

        Picture(int width, int height, int[] pixels) {
            this.width = width;
            this.height = height;
            this.pixels = pixels;
        }
    }

    /** One drawn size of the picture: a texture rebuilt when that size calls for another halving. */
    public static final class Slot {
        private Texture texture;
        private int mipLevels = -1;
        private int width;
        private int height;

        /**
         * Draws the picture centered on the GUI point, its longer side twice the size, turned clockwise by the angle.
         * The color's alpha fades it; its own colors stay.
         */
        public void draw(Renderer renderer, Textures textures, Picture picture, float centerX, float centerY,
                         int size, float scale, float guiScale, double angle, int argb) {
            if (argb >>> 24 == 0) {
                return;
            }
            int target = Math.max(1, Math.min(MAX_TEXTURE_SIZE, (int) Math.ceil(2 * size * scale * guiScale)));
            int levels = mipLevels(picture, target);
            if (texture == null || levels != mipLevels) {
                release(textures);
                Picture scaled = downscale(picture, target);
                texture = textures.create(scaled.width, scaled.height, scaled.pixels);
                width = scaled.width;
                height = scaled.height;
                mipLevels = levels;
            }
            double perPixel = 2.0 * size * scale / Math.max(width, height);
            float drawnWidth = (float) (width * perPixel);
            float drawnHeight = (float) (height * perPixel);
            renderer.pushTransform();
            renderer.translate(centerX, centerY);
            if (angle != 0) {
                renderer.rotate((float) angle);
            }
            renderer.texture(texture, -drawnWidth / 2, -drawnHeight / 2, drawnWidth, drawnHeight, argb | 0xFFFFFF);
            renderer.popTransform();
        }

        public void release(Textures textures) {
            if (texture != null) {
                textures.release(texture);
                texture = null;
                mipLevels = -1;
            }
        }
    }
}
