package cc.recte.module.impl.cosmetic;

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
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * The sword skin models and their textures, each loaded the first time it is drawn. The watch, the Ledger and the
 * silicone case ship with Recte. Recte may not redistribute the knives or the Galaxy finish they share, so those are
 * read from the user's imports, {@code config/recte/imported/knives/}, named as in the reference's knives folder. A
 * model whose files are not all there is looked for again on later frames; one that fails to load is logged once and
 * stays unavailable until {@link #retry}.
 */
public final class KnifeAssets {
    private static final Logger LOGGER = LogManager.getLogger(KnifeAssets.class);
    private static final String SHIPPED = "/assets/recte/cosmetics/knives/";
    private static final String SLIM_WATCH = "dress_watch_slim.bin";
    /** Far above the knives' 1024 pixels; anything larger is refused before it is decoded. */
    private static final int MAX_SIDE = 4096;

    private final Path importRoot;
    private final ImportedFile.Clock clock;
    private final Map<String, ImportedFile> imports = new HashMap<String, ImportedFile>();
    private final Map<KnifeModel, KnifeMesh> meshes = new EnumMap<KnifeModel, KnifeMesh>(KnifeModel.class);
    private final Map<KnifeModel, String> failures = new EnumMap<KnifeModel, String>(KnifeModel.class);
    private KnifeMesh slimWatch;
    private boolean galaxyLoaded;
    private String galaxyFailure;

    public KnifeAssets() {
        this(null, new ImportedFile.Clock());
    }

    /** Imports under the given folder instead of the game's, for tests. */
    KnifeAssets(Path importRoot, ImportedFile.Clock clock) {
        this.importRoot = importRoot;
        this.clock = clock;
    }

    /**
     * The mesh to draw, loading the model if its files are all there; null while it is unavailable. Slim arms wear
     * the narrower watch strap.
     */
    public KnifeMesh mesh(KnifeModel model, boolean slimArms, KnifeGame game) {
        KnifeMesh mesh = meshes.get(model);
        if (mesh == null) {
            if (failure(model) != null || !missing(model).isEmpty()
                    || model.isKnife() && !galaxyLoaded && !loadGalaxy(game)) {
                return null;
            }
            mesh = load(model, game);
            if (mesh == null) {
                return null;
            }
        }
        return model == KnifeModel.LUXURY_WATCH && slimArms ? slimWatch : mesh;
    }

    public boolean isLoaded(KnifeModel model) {
        return meshes.containsKey(model);
    }

    /** The Model list's label for the model, marked while its files are not all imported. */
    public String label(KnifeModel model) {
        return missing(model).isEmpty() ? model.label() : model.label() + " (not imported)";
    }

    /** The files the model still needs, or why it failed to load; empty once it can be drawn. */
    public String status(KnifeModel model) {
        List<String> missing = missing(model);
        if (!missing.isEmpty()) {
            return "Import these files from the reference's knives folder to draw the " + model.label() + ": "
                    + String.join(", ", missing);
        }
        String failure = failure(model);
        return failure == null ? "" : "The " + model.label() + " could not be loaded, so swords stay vanilla. "
                + failure;
    }

    /** The files still to import for the model, as paths under the game folder; empty for shipped models. */
    List<String> missing(KnifeModel model) {
        List<String> missing = new ArrayList<String>();
        if (!model.isImported()) {
            return missing;
        }
        for (String file : new String[] {model.assetId() + ".bin", model.assetId() + ".png", KnifeFinish.LAYERS[0]
                + ".png", KnifeFinish.LAYERS[1] + ".png", KnifeFinish.LAYERS[2] + ".png"}) {
            ImportedFile imported = imported(file);
            if (!imported.isPresent()) {
                missing.add(imported.location());
            }
        }
        return missing;
    }

    /** Why the model could not be loaded, naming the file; null unless loading it failed. */
    String failure(KnifeModel model) {
        String failure = failures.get(model);
        return failure == null && model.isKnife() ? galaxyFailure : failure;
    }

    /** Lets models that failed to load try again, as after the user replaced a broken file. */
    public void retry() {
        failures.clear();
        galaxyFailure = null;
    }

    private KnifeMesh load(KnifeModel model, KnifeGame game) {
        String file = model.assetId() + ".bin";
        try {
            KnifeMesh mesh = KnifeMesh.parse(read(model, file));
            KnifeMesh slim = null;
            if (model == KnifeModel.LUXURY_WATCH) {
                file = SLIM_WATCH;
                // Both straps carry the regular watch's case.
                slim = KnifeMesh.parse(read(model, file)).sharing(mesh, "case");
            }
            file = model.assetId() + ".png";
            Pixels albedo = decode(read(model, file));
            if (model.isKnife()) {
                mesh = mesh.shaded(albedo.width, albedo.height, albedo.argb);
            }
            game.upload(KnifeFrame.texture(model), albedo.width, albedo.height, albedo.argb);
            meshes.put(model, mesh);
            if (slim != null) {
                slimWatch = slim;
            }
            return mesh;
        } catch (IOException e) {
            String where = location(model, file);
            failures.put(model, where + ": " + e.getMessage());
            LOGGER.error("Could not load the " + model.option() + " sword skin from " + where
                    + "; swords stay vanilla", e);
            return null;
        }
    }

    private boolean loadGalaxy(KnifeGame game) {
        String file = KnifeFinish.LAYERS[0] + ".png";
        try {
            for (int layer = 0; layer < KnifeFinish.LAYERS.length; layer++) {
                file = KnifeFinish.LAYERS[layer] + ".png";
                Pixels pixels = decode(imported(file).read());
                game.upload(KnifeFrame.layerTexture(layer), pixels.width, pixels.height, pixels.argb);
            }
            galaxyLoaded = true;
            return true;
        } catch (IOException e) {
            String where = imported(file).location();
            galaxyFailure = where + ": " + e.getMessage();
            LOGGER.error("Could not load the Galaxy blade finish from " + where + "; knives stay vanilla swords", e);
            return false;
        }
    }

    private byte[] read(KnifeModel model, String file) throws IOException {
        if (model.isImported()) {
            return imported(file).read();
        }
        InputStream in = KnifeAssets.class.getResourceAsStream(SHIPPED + file);
        if (in == null) {
            throw new IOException("missing from Recte's jar");
        }
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] chunk = new byte[65536];
            for (int read; (read = in.read(chunk)) != -1; ) {
                bytes.write(chunk, 0, read);
            }
            return bytes.toByteArray();
        } finally {
            in.close();
        }
    }

    private String location(KnifeModel model, String file) {
        return model.isImported() ? imported(file).location() : "assets/recte/cosmetics/knives/" + file;
    }

    private ImportedFile imported(String file) {
        ImportedFile imported = imports.get(file);
        if (imported == null) {
            imported = new ImportedFile(importRoot, "knives/" + file, clock);
            imports.put(file, imported);
        }
        return imported;
    }

    private static Pixels decode(byte[] bytes) throws IOException {
        try (ImageInputStream input = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new IOException("not an image");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width > MAX_SIDE || height > MAX_SIDE) {
                    throw new IOException(width + "x" + height + " is over " + MAX_SIDE + " pixels on a side");
                }
                BufferedImage image = reader.read(0);
                return new Pixels(width, height, image.getRGB(0, 0, width, height, null, 0, width));
            } finally {
                reader.dispose();
            }
        } catch (RuntimeException e) {
            // ImageIO's decoders throw unchecked exceptions on some corrupt files; a bad import must not end the frame.
            throw new IOException("not a readable image", e);
        }
    }

    private static final class Pixels {
        final int width;
        final int height;
        /** Row-major ARGB. */
        final int[] argb;

        Pixels(int width, int height, int[] argb) {
            this.width = width;
            this.height = height;
            this.argb = argb;
        }
    }
}
