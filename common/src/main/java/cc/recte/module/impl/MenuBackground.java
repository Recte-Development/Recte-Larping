package cc.recte.module.impl;

import cc.recte.Recte;
import cc.recte.gui.anim.Animation;
import cc.recte.gui.render.Canvas;
import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.platform.Texture;
import cc.recte.platform.Textures;
import cc.recte.setting.ActionSetting;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;
import cc.recte.theme.Colors;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.DirectoryIteratorException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Shows one of the user's PNG or JPG images from {@code config/recte/backgrounds} as the menu wallpaper, under
 * the side waves: fitted to the screen, faded in and dimmed. The folder is read when the game starts and again on
 * Refresh images.
 */
public final class MenuBackground extends Module {
    static final String NONE = "None";
    static final String FILL = "Fill";
    static final String FIT = "Fit";
    static final String STRETCH = "Stretch";
    private static final String MAIN_MENU = "Main menu";
    private static final Logger LOGGER = LogManager.getLogger(MenuBackground.class);
    private static final int MAX_IMAGES = 256;
    private static final int MAX_BYTES = 64 * 1024 * 1024;
    private static final int MAX_SIDE = 8192;
    private static final long MAX_PIXELS = 40_000_000L;
    private static final long RETRY_NANOS = TimeUnit.SECONDS.toNanos(30);
    private static final int FADE_IN_MS = 260;
    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
    private static final ExecutorService DECODER = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "Recte-MenuWallpaper");
        thread.setDaemon(true);
        return thread;
    });

    private final Path folder;
    private final ModeSetting image;
    private final ModeSetting fit;
    private final NumberSetting dim;
    private final ModeSetting showOn;
    private final BooleanSetting sideWaves;
    private final Animation fadeIn = new Animation(0.0);
    // Render thread only.
    private Texture texture;
    private String shownName;
    private CompletableFuture<Decoded> loading;
    private String loadingName;
    private String failedName;
    private long failedAt;
    /** What went wrong last, for the status line, until the selection changes or a refresh succeeds. */
    private String problem;

    public MenuBackground() {
        this(Recte.platform().configDir().resolve("backgrounds"));
    }

    MenuBackground(Path folder) {
        super("Menu Background", "Use your own PNG or JPG as the main menu background", Category.VISUALS);
        this.folder = folder;
        image = add(new ModeSetting("Image", "Choose a PNG or JPG from config/recte/backgrounds", NONE, NONE));
        image.onChange(() -> {
            problem = null;
            failedName = null;
        });
        fit = add(new ModeSetting("Fit",
                "Fill covers the screen and crops the edges, Fit shows the whole image, Stretch ignores its shape",
                FILL, FILL, FIT, STRETCH));
        dim = add(new NumberSetting("Dim", "Darkens the image so buttons and text stay readable, in percent", 25, 0,
                80, 1));
        showOn = add(new ModeSetting("Show On", "The main menu only, or also behind the click GUI outside a world",
                MAIN_MENU, MAIN_MENU, "All menus"));
        sideWaves = add(new BooleanSetting("Side Waves", "Keep the menu's monochrome side waves over the image",
                false));
        add(new ActionSetting("Refresh images", "Reads config/recte/backgrounds again, for images added or removed",
                this::refresh));
        add(new ActionSetting("Open backgrounds folder", "Opens config/recte/backgrounds in your file manager",
                this::openFolder));
        refresh();
    }

    /** Lists the folder's images as the Image options; a chosen image that is gone falls back to None. */
    private void refresh() {
        try {
            Files.createDirectories(folder);
            List<String> options = new ArrayList<String>();
            options.add(NONE);
            options.addAll(listImages(folder));
            image.setOptions(options);
            problem = null;
            failedName = null;
        } catch (IOException e) {
            problem = "Could not read the backgrounds folder";
            LOGGER.warn("Could not read the menu backgrounds folder " + folder, e);
        }
    }

    private void openFolder() {
        try {
            Files.createDirectories(folder);
            Recte.platform().openFolder(folder);
        } catch (IOException | RuntimeException e) {
            // RuntimeException too: versions without a file manager hook and headless desktops throw unchecked.
            problem = "Could not open the backgrounds folder";
            LOGGER.warn("Could not open the menu backgrounds folder " + folder, e);
        }
    }

    @Override
    public String status() {
        return "Put a PNG or JPG in config/recte/backgrounds, refresh, then pick it under Image.\n" + state();
    }

    private String state() {
        if (!isEnabled()) {
            return "Standard menu background";
        }
        if (problem != null) {
            return problem;
        }
        String wanted = image.get();
        if (NONE.equals(wanted)) {
            return image.options().size() > 1 ? "Choose an image" : "Add a PNG or JPG to the backgrounds folder";
        }
        if (texture != null && wanted.equals(shownName)) {
            return shownName + " (" + texture.width() + "x" + texture.height() + ")";
        }
        return "Loading " + wanted;
    }

    /** Whether the menu should still draw its side waves over a drawn image. */
    public boolean keepsSideWaves() {
        return sideWaves.isOn();
    }

    /**
     * Draws the image over the whole screen, fitted, faded in and dimmed, and returns whether it drew. Starts
     * loading a newly chosen image and keeps showing the previous one until it is ready.
     */
    public boolean draw(Canvas canvas, int width, int height, boolean mainMenu) {
        return draw(canvas, Recte.platform().textures(), width, height, mainMenu);
    }

    boolean draw(Canvas canvas, Textures textures, int width, int height, boolean mainMenu) {
        if (!isEnabled() || !mainMenu && showOn.is(MAIN_MENU)) {
            return false;
        }
        update(textures);
        if (texture == null) {
            return false;
        }
        double alpha = fadeIn.animateTo(1.0, FADE_IN_MS);
        Placement place = Placement.of(fit.get(), texture.width(), texture.height(), width, height);
        canvas.texture(texture, place.x, place.y, place.width, place.height, place.u0, place.v0, place.u1, place.v1,
                Colors.withAlpha(0xFFFFFFFF, alpha));
        canvas.rect(0f, 0f, width, height, Colors.withAlpha(0xFF000000, dim.get() / 100.0 * alpha));
        return true;
    }

    private void update(Textures textures) {
        String wanted = image.get();
        if (NONE.equals(wanted)) {
            release(textures);
            loading = null;
            return;
        }
        if (wanted.equals(shownName)) {
            return;
        }
        if (loading != null && wanted.equals(loadingName)) {
            if (loading.isDone()) {
                finishLoading(textures, wanted);
            }
            return;
        }
        if (wanted.equals(failedName) && System.nanoTime() - failedAt < RETRY_NANOS) {
            return;
        }
        loadingName = wanted;
        loading = CompletableFuture.supplyAsync(() -> {
            try {
                return decode(folder, wanted);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }, DECODER);
    }

    private void finishLoading(Textures textures, String name) {
        CompletableFuture<Decoded> done = loading;
        loading = null;
        Decoded decoded;
        try {
            decoded = done.join();
        } catch (CompletionException e) {
            failedName = name;
            failedAt = System.nanoTime();
            problem = "Could not load " + name + ": " + e.getCause().getMessage();
            LOGGER.warn("Could not load the menu background " + name + "; trying again in 30 seconds", e.getCause());
            return;
        }
        Texture created;
        try {
            created = textures.create(decoded.width, decoded.height, decoded.argb);
        } catch (RuntimeException e) {
            // Platforms refuse images over the GPU's texture limit and report GL out-of-memory as exceptions.
            failedName = name;
            failedAt = System.nanoTime();
            problem = "Could not upload " + name;
            LOGGER.warn("Could not upload the menu background " + name + " (" + decoded.width + "x" + decoded.height
                    + "); trying again in 30 seconds", e);
            return;
        }
        release(textures);
        texture = created;
        shownName = name;
        problem = null;
        fadeIn.snap(0.0);
    }

    private void release(Textures textures) {
        if (texture != null) {
            textures.release(texture);
            texture = null;
            shownName = null;
        }
    }

    @Override
    protected void onDisable() {
        loading = null;
        if (texture != null) {
            release(Recte.platform().textures());
        }
    }

    /**
     * Image file names in the folder, sorted ignoring case, at most 256: regular files named 5 to 128 characters,
     * without path separators, control characters or a leading dot, ending in .png, .jpg or .jpeg.
     */
    static List<String> listImages(Path folder) throws IOException {
        List<String> names = new ArrayList<String>();
        if (!Files.isDirectory(folder)) {
            return names;
        }
        try (DirectoryStream<Path> entries = Files.newDirectoryStream(folder)) {
            for (Path entry : entries) {
                String name = entry.getFileName().toString();
                if (isImageName(name) && Files.isRegularFile(entry)) {
                    names.add(name);
                }
            }
        } catch (DirectoryIteratorException e) {
            throw e.getCause();
        }
        Collections.sort(names, String.CASE_INSENSITIVE_ORDER);
        return names.size() > MAX_IMAGES ? new ArrayList<String>(names.subList(0, MAX_IMAGES)) : names;
    }

    static boolean isImageName(String name) {
        if (name.length() < 5 || name.length() > 128 || name.startsWith(".")) {
            return false;
        }
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (c == '/' || c == '\\' || Character.isISOControl(c)) {
                return false;
            }
        }
        String lower = name.toLowerCase(Locale.ROOT);
        return lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg");
    }

    /**
     * Reads and decodes an image from the folder, refusing names that leave it, files over 64 MiB, content that
     * is neither PNG nor JPEG, and images over 8192 pixels on a side or 40 megapixels.
     */
    static Decoded decode(Path folder, String name) throws IOException {
        Path file = folder.resolve(name).normalize();
        if (!isImageName(name) || !folder.normalize().equals(file.getParent())) {
            throw new IOException(name + " is not an image name in " + folder);
        }
        byte[] bytes = readAtMost(file, MAX_BYTES);
        if (!startsWith(bytes, PNG_SIGNATURE) && !(bytes.length >= 3 && (bytes[0] & 0xFF) == 0xFF
                && (bytes[1] & 0xFF) == 0xD8 && (bytes[2] & 0xFF) == 0xFF)) {
            throw new IOException(name + " is not a PNG or JPEG image");
        }
        try (ImageInputStream input = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new IOException(name + " is unreadable: no decoder for it");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width > MAX_SIDE || height > MAX_SIDE || (long) width * height > MAX_PIXELS) {
                    throw new IOException(name + " is " + width + "x" + height
                            + "; images must be at most 8192 pixels on a side and 40 megapixels");
                }
                BufferedImage picture = reader.read(0);
                return new Decoded(width, height, picture.getRGB(0, 0, width, height, null, 0, width));
            } finally {
                reader.dispose();
            }
        }
    }

    private static byte[] readAtMost(Path file, int limit) throws IOException {
        try (InputStream in = Files.newInputStream(file)) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[65536];
            for (int read = in.read(buffer); read != -1; read = in.read(buffer)) {
                bytes.write(buffer, 0, read);
                if (bytes.size() > limit) {
                    throw new IOException(file.getFileName() + " is over 64 MiB");
                }
            }
            return bytes.toByteArray();
        }
    }

    private static boolean startsWith(byte[] bytes, byte[] prefix) {
        if (bytes.length < prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if (bytes[i] != prefix[i]) {
                return false;
            }
        }
        return true;
    }

    /** Pixels decoded off the render thread, uploaded on it. */
    static final class Decoded {
        final int width;
        final int height;
        /** Row-major ARGB. */
        final int[] argb;

        Decoded(int width, int height, int[] argb) {
            this.width = width;
            this.height = height;
            this.argb = argb;
        }
    }

    /** Where an image goes on a screen and which part of it shows, as texture coordinates from 0 to 1. */
    static final class Placement {
        final float x;
        final float y;
        final float width;
        final float height;
        final float u0;
        final float v0;
        final float u1;
        final float v1;

        private Placement(float x, float y, float width, float height, float u0, float v0, float u1, float v1) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.u0 = u0;
            this.v0 = v0;
            this.u1 = u1;
            this.v1 = v1;
        }

        /**
         * Stretch covers the screen, ignoring the image's shape. Fit scales the whole image to fit and centers it.
         * Fill scales it to cover the screen and crops the overflow equally from both sides.
         */
        static Placement of(String fit, int imageWidth, int imageHeight, float screenWidth, float screenHeight) {
            if (STRETCH.equals(fit)) {
                return new Placement(0f, 0f, screenWidth, screenHeight, 0f, 0f, 1f, 1f);
            }
            float acrossX = screenWidth / imageWidth;
            float acrossY = screenHeight / imageHeight;
            if (FIT.equals(fit)) {
                float scale = Math.min(acrossX, acrossY);
                float width = imageWidth * scale;
                float height = imageHeight * scale;
                return new Placement((screenWidth - width) / 2f, (screenHeight - height) / 2f, width, height,
                        0f, 0f, 1f, 1f);
            }
            float scale = Math.max(acrossX, acrossY);
            float shownU = acrossX / scale;
            float shownV = acrossY / scale;
            return new Placement(0f, 0f, screenWidth, screenHeight, (1f - shownU) / 2f, (1f - shownV) / 2f,
                    (1f + shownU) / 2f, (1f + shownV) / 2f);
        }
    }
}
