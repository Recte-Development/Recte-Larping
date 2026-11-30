package cc.recte.module.impl.anim;

import cc.recte.Recte;
import cc.recte.platform.Texture;
import cc.recte.platform.Textures;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

/**
 * The wheel's emotes, in the reference's order. Each is an Emotecraft file with a 192 pixel icon beside it, bundled
 * under {@code assets/recte/emotes/} or, for one Recte may not ship, imported by the user under
 * {@code <config>/imported/} at the path the reference keeps it.
 */
public final class EmoteCatalog {
    /** The slot choice for no emote. */
    public static final String EMPTY = "Empty";
    private static final List<Emote> EMOTES = Arrays.asList(
            new Emote("Take the L", "take_the_l", null, false),
            new Emote("Floss", "floss", null, false),
            new Emote("Maybach Bounce", "maybach_bounce", EmoteProp.MAYBACH, false),
            new Emote("Money Spread", "money_spread", EmoteProp.CASH_FANS, false),
            new Emote("AK Spray", "ak_spray", EmoteProp.AK47, false),
            new Emote("Crypto Mining", "crypto_mining", EmoteProp.CRYPTO_ROCK, false),
            // A converted Roblox animation with no licence to redistribute.
            new Emote("Sad", "sad", null, true));
    private static final Logger LOGGER = LogManager.getLogger(EmoteCatalog.class);

    private EmoteCatalog() {
    }

    public static String[] names() {
        String[] names = new String[EMOTES.size()];
        for (int i = 0; i < names.length; i++) {
            names[i] = EMOTES.get(i).name;
        }
        return names;
    }

    /** {@link #EMPTY}, then every emote. */
    public static String[] slotOptions() {
        String[] names = names();
        String[] options = new String[names.length + 1];
        options[0] = EMPTY;
        System.arraycopy(names, 0, options, 1, names.length);
        return options;
    }

    public static List<Emote> emotes() {
        return EMOTES;
    }

    /** Null for {@link #EMPTY} and names not in the catalog. */
    public static Emote byName(String name) {
        for (Emote emote : EMOTES) {
            if (emote.name.equals(name)) {
                return emote;
            }
        }
        return null;
    }

    /** Reads {@code assets/recte/emotes/<file>.json}. */
    public static EmoteAnimation bundled(String file) throws IOException {
        String path = "/assets/recte/emotes/" + file + ".json";
        try (InputStream in = EmoteCatalog.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IOException("Missing " + path);
            }
            return EmoteAnimation.parse(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
    }

    public static final class Emote {
        private final String name;
        private final String file;
        private final EmoteProp prop;
        private final boolean imported;
        private EmoteAnimation animation;
        private boolean broken;
        private Texture importedIcon;
        private long loadedStamp = Long.MIN_VALUE;
        /** The imported file that last failed to load, retried once either file changes. */
        private String failure;
        private long failedStamp;

        private Emote(String name, String file, EmoteProp prop, boolean imported) {
            this.name = name;
            this.file = file;
            this.prop = prop;
            this.imported = imported;
        }

        public String name() {
            return name;
        }

        /** Null for an emote without one. */
        public EmoteProp prop() {
            return prop;
        }

        /** Loaded from the user's config folder rather than bundled. */
        public boolean isImported() {
            return imported;
        }

        /** Sound event path in the recte namespace, which an emote music resource pack can provide. */
        String music() {
            return "emote." + file;
        }

        /** Relative to the config folder; only for an imported emote. */
        public String importedAnimation() {
            return "imported/emotes/" + file + ".json";
        }

        /** Relative to the config folder; only for an imported emote. */
        public String importedIcon() {
            return "imported/textures/gui/emotes/" + file + ".png";
        }

        /**
         * Why the emote cannot play, such as "needs imported/emotes/sad.json"; null when it can. Bundled emotes are
         * always playable here; one whose file is broken is logged when it fails to load.
         */
        public String problem() {
            return imported ? problem(Recte.platform().configDir()) : null;
        }

        String problem(Path configDir) {
            if (!imported) {
                return null;
            }
            for (String path : new String[]{importedAnimation(), importedIcon()}) {
                if (!Files.isRegularFile(configDir.resolve(path))) {
                    return "needs " + path;
                }
            }
            return failure != null && failedStamp == stamp(configDir) ? "could not read " + failure : null;
        }

        /** Read on first use; null if it does not load, which is logged. */
        public EmoteAnimation animation() {
            return animation(imported ? Recte.platform().configDir() : null);
        }

        /** The config folder is only read for an imported emote. */
        EmoteAnimation animation(Path configDir) {
            if (!imported) {
                if (animation == null && !broken) {
                    try {
                        animation = bundled(file);
                        logIgnored();
                    } catch (IOException | RuntimeException e) {
                        broken = true;
                        LOGGER.warn("Could not load bundled emote " + name + "; its slots stay empty", e);
                    }
                }
                return animation;
            }
            long stamp = stamp(configDir);
            if (animation != null && stamp == loadedStamp) {
                return animation;
            }
            if (problem(configDir) != null) {
                return null;
            }
            Path path = configDir.resolve(importedAnimation());
            try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                animation = EmoteAnimation.parse(reader);
                loadedStamp = stamp;
                logIgnored();
            } catch (IOException | RuntimeException e) {
                animation = null;
                failure = importedAnimation();
                failedStamp = stamp;
                LOGGER.warn("Could not read imported emote " + path, e);
            }
            return animation;
        }

        private void logIgnored() {
            if (!animation.ignored().isEmpty()) {
                LOGGER.info("Emote {} uses keys Recte does not play: {}", name, animation.ignored());
            }
        }

        /** The wheel icon; null while an imported icon is missing or unreadable. Call on the render thread. */
        public Texture icon(Textures textures) {
            if (!imported) {
                return textures.get("emotes/" + file + ".png");
            }
            Path configDir = Recte.platform().configDir();
            if (importedIcon != null || problem(configDir) != null) {
                return importedIcon;
            }
            Path path = configDir.resolve(importedIcon());
            try (InputStream in = Files.newInputStream(path)) {
                BufferedImage image = ImageIO.read(in);
                if (image == null) {
                    throw new IOException("Not an image Java can read");
                }
                int width = image.getWidth();
                int height = image.getHeight();
                importedIcon = textures.create(width, height, image.getRGB(0, 0, width, height, null, 0, width));
            } catch (IOException | RuntimeException e) {
                failure = importedIcon();
                failedStamp = stamp(configDir);
                LOGGER.warn("Could not read imported emote icon " + path, e);
            }
            return importedIcon;
        }

        /** Changes whenever either imported file is replaced. */
        private long stamp(Path configDir) {
            try {
                return Files.getLastModifiedTime(configDir.resolve(importedAnimation())).toMillis() * 31
                        + Files.getLastModifiedTime(configDir.resolve(importedIcon())).toMillis();
            } catch (IOException e) {
                return Long.MIN_VALUE + 1;
            }
        }
    }
}
