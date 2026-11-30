package cc.recte.module.impl.anim;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;

/** The emotes Recte ships, each an Emotecraft file under {@code assets/recte/emotes/} with a wheel icon beside it. */
public final class EmoteCatalog {
    /** The slot choice for no emote. */
    public static final String EMPTY = "Empty";
    private static final List<Emote> EMOTES = Collections.singletonList(new Emote("Floss", "floss"));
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

    /** Null for {@link #EMPTY} and names not in the catalog. */
    public static Emote byName(String name) {
        for (Emote emote : EMOTES) {
            if (emote.name.equals(name)) {
                return emote;
            }
        }
        return null;
    }

    public static final class Emote {
        private final String name;
        private final String file;
        private EmoteAnimation animation;
        private boolean broken;

        private Emote(String name, String file) {
            this.name = name;
            this.file = file;
        }

        public String name() {
            return name;
        }

        /** The 192 pixel wheel icon, a path for {@link cc.recte.platform.Textures#get}. */
        public String icon() {
            return "emotes/" + file + ".png";
        }

        /** Sound event path in the recte namespace, which an emote music resource pack can provide. */
        String music() {
            return "emote." + file;
        }

        /** Read on first use; null if the bundled file does not load, which is logged once. */
        EmoteAnimation animation() {
            if (animation != null || broken) {
                return animation;
            }
            String path = "/assets/recte/emotes/" + file + ".json";
            try (InputStream in = EmoteCatalog.class.getResourceAsStream(path)) {
                if (in == null) {
                    throw new IOException("Missing " + path);
                }
                animation = EmoteAnimation.parse(new InputStreamReader(in, StandardCharsets.UTF_8));
                if (!animation.ignored().isEmpty()) {
                    LOGGER.info("Emote {} uses keys Recte does not play: {}", name, animation.ignored());
                }
            } catch (IOException | RuntimeException e) {
                broken = true;
                LOGGER.warn("Could not load bundled emote " + name + "; its slots stay empty", e);
            }
            return animation;
        }
    }
}
