package cc.recte.module.impl.misc;

import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Iterator;

/** Turns an image file into the 128x128 picture of a map, as straight (not premultiplied) ARGB. */
public final class MapArtImage {
    public static final int SIZE = 128;
    private static final long MAX_FILE_BYTES = 32L << 20;
    // Large photos are subsampled while decoding, so they never need more than a few megabytes.
    private static final int MAX_DECODED_SIDE = 1024;

    private MapArtImage() {
    }

    /**
     * Reads the image, crops it to a centered square and scales it to 128x128. With a palette, every pixel becomes
     * the nearest palette color, dithered or not, and transparent pixels stay transparent. Reads PNG, JPEG, BMP and
     * GIF; throws IOException saying what is wrong with the file.
     */
    public static int[] load(Path file, int[] palette, boolean dither) throws IOException {
        if (Files.size(file) > MAX_FILE_BYTES) {
            throw new IOException("the file is larger than 32 MiB");
        }
        BufferedImage image = decode(file);
        int width = image.getWidth();
        int height = image.getHeight();
        int[] pixels = cover(image.getRGB(0, 0, width, height, null, 0, width), width, height);
        return palette == null ? pixels : quantize(pixels, palette, dither);
    }

    private static BufferedImage decode(Path file) throws IOException {
        ImageInputStream input = ImageIO.createImageInputStream(file.toFile());
        if (input == null) {
            throw new IOException("the file cannot be opened");
        }
        try {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new IOException("the file is not a PNG, JPEG, BMP or GIF image");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                int step = (Math.max(reader.getWidth(0), reader.getHeight(0)) + MAX_DECODED_SIDE - 1) / MAX_DECODED_SIDE;
                ImageReadParam param = reader.getDefaultReadParam();
                if (step > 1) {
                    param.setSourceSubsampling(step, step, 0, 0);
                }
                return reader.read(0, param);
            } finally {
                reader.dispose();
            }
        } finally {
            input.close();
        }
    }

    /**
     * Scales the ARGB image so it covers 128x128, cropping the longer side evenly, by averaging the source area under
     * each output pixel. Colors are averaged weighted by alpha, so transparent pixels do not darken edges.
     */
    static int[] cover(int[] source, int width, int height) {
        double span = Math.min((double) width / SIZE, (double) height / SIZE);
        double left = (width - SIZE * span) / 2;
        double top = (height - SIZE * span) / 2;
        int[] out = new int[SIZE * SIZE];
        for (int oy = 0; oy < SIZE; oy++) {
            double y0 = top + oy * span;
            double y1 = y0 + span;
            for (int ox = 0; ox < SIZE; ox++) {
                double x0 = left + ox * span;
                double x1 = x0 + span;
                double area = 0;
                double alpha = 0;
                double red = 0;
                double green = 0;
                double blue = 0;
                for (int sy = (int) Math.floor(y0); sy < y1; sy++) {
                    double rowWeight = Math.min(y1, sy + 1) - Math.max(y0, sy);
                    int row = Math.min(height - 1, sy) * width;
                    for (int sx = (int) Math.floor(x0); sx < x1; sx++) {
                        double weight = rowWeight * (Math.min(x1, sx + 1) - Math.max(x0, sx));
                        int pixel = source[row + Math.min(width - 1, sx)];
                        double opacity = (pixel >>> 24) / 255.0 * weight;
                        area += weight;
                        alpha += opacity;
                        red += (pixel >> 16 & 0xFF) * opacity;
                        green += (pixel >> 8 & 0xFF) * opacity;
                        blue += (pixel & 0xFF) * opacity;
                    }
                }
                int a = (int) Math.round(255 * alpha / area);
                out[oy * SIZE + ox] = a == 0 ? 0 : a << 24 | (int) Math.round(red / alpha) << 16
                        | (int) Math.round(green / alpha) << 8 | (int) Math.round(blue / alpha);
            }
        }
        return out;
    }

    /**
     * Replaces each pixel with the nearest palette color, compared with the "redmean" weighting that tracks perceived
     * difference better than plain RGB distance. Dithering spreads each pixel's error to its neighbors
     * (Floyd-Steinberg). Pixels under half opacity become transparent, as on a real map.
     */
    static int[] quantize(int[] pixels, int[] palette, boolean dither) {
        int[] out = new int[pixels.length];
        // Error carried into this row and the next, per channel, with a pixel of margin at each end.
        float[][] current = new float[3][SIZE + 2];
        float[][] next = new float[3][SIZE + 2];
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int pixel = pixels[y * SIZE + x];
                if (pixel >>> 24 < 128) {
                    continue;
                }
                float red = clampChannel((pixel >> 16 & 0xFF) + current[0][x + 1]);
                float green = clampChannel((pixel >> 8 & 0xFF) + current[1][x + 1]);
                float blue = clampChannel((pixel & 0xFF) + current[2][x + 1]);
                int color = nearest(palette, red, green, blue);
                out[y * SIZE + x] = 0xFF000000 | color;
                if (dither) {
                    spread(current, next, x + 1, 0, red - (color >> 16 & 0xFF));
                    spread(current, next, x + 1, 1, green - (color >> 8 & 0xFF));
                    spread(current, next, x + 1, 2, blue - (color & 0xFF));
                }
            }
            float[][] swap = current;
            current = next;
            next = swap;
            for (float[] channel : next) {
                Arrays.fill(channel, 0);
            }
        }
        return out;
    }

    private static void spread(float[][] current, float[][] next, int x, int channel, float error) {
        current[channel][x + 1] += error * 7 / 16;
        next[channel][x - 1] += error * 3 / 16;
        next[channel][x] += error * 5 / 16;
        next[channel][x + 1] += error / 16;
    }

    private static float clampChannel(float value) {
        return Math.max(0, Math.min(255, value));
    }

    private static int nearest(int[] palette, float red, float green, float blue) {
        int best = palette[0];
        double bestDistance = Double.MAX_VALUE;
        for (int color : palette) {
            float dr = red - (color >> 16 & 0xFF);
            float dg = green - (color >> 8 & 0xFF);
            float db = blue - (color & 0xFF);
            float meanRed = (red + (color >> 16 & 0xFF)) / 2;
            double distance = (2 + meanRed / 256) * dr * dr + 4 * dg * dg + (2 + (255 - meanRed) / 256) * db * db;
            if (distance < bestDistance) {
                bestDistance = distance;
                best = color;
            }
        }
        return best & 0xFFFFFF;
    }

    /** A copy with each color multiplied by its alpha, for versions that draw maps with premultiplied blending. */
    public static int[] premultiplied(int[] argb) {
        int[] out = new int[argb.length];
        for (int i = 0; i < argb.length; i++) {
            int pixel = argb[i];
            int alpha = pixel >>> 24;
            out[i] = alpha << 24 | (pixel >> 16 & 0xFF) * alpha / 255 << 16 | (pixel >> 8 & 0xFF) * alpha / 255 << 8
                    | (pixel & 0xFF) * alpha / 255;
        }
        return out;
    }
}
