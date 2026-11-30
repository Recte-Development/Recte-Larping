package cc.recte.gui.widget;

import cc.recte.platform.Platform;
import cc.recte.platform.Sounds;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.function.BooleanSupplier;

/**
 * The click GUI's sounds, as the reference plays them: on the Interface slider, the slider sound at most once per
 * 40 ms. Silent until a click GUI opens, while the GUI sounds preference is off, and for the rest of the session
 * once the platform says it has no sounds yet.
 */
public final class GuiSounds {
    public enum Sound {
        OPEN("gui.open"), CLOSE("gui.close"), CLICK("gui.click"), SLIDER("gui.slider"), TYPING("gui.typing", 0.7f),
        CATEGORY("gui.category"), OFF("gui.off"), ON("gui.on"), SETTINGS_OPEN("gui.settings_open"),
        SETTINGS_CLOSE("gui.settings_close");

        final String event;
        final float volume;

        Sound(String event) {
            this(event, 0.8f);
        }

        Sound(String event, float volume) {
            this.event = event;
            this.volume = volume;
        }
    }

    private static final Logger LOGGER = LogManager.getLogger(GuiSounds.class);
    private static final long SLIDER_GAP_NANOS = 40_000_000L;

    private static Platform platform;
    private static BooleanSupplier enabled = () -> false;
    private static boolean unsupported;
    private static long lastSlider = Long.MIN_VALUE;

    private GuiSounds() {
    }

    /** Plays through the platform from now on, while {@code enabled} holds. */
    public static void use(Platform target, BooleanSupplier isEnabled) {
        platform = target;
        enabled = isEnabled;
    }

    public static void play(Sound sound) {
        play(sound, System.nanoTime());
    }

    static void play(Sound sound, long nowNanos) {
        if (platform == null || unsupported || !enabled.getAsBoolean()) {
            return;
        }
        if (sound == Sound.SLIDER) {
            if (lastSlider != Long.MIN_VALUE && nowNanos - lastSlider < SLIDER_GAP_NANOS) {
                return;
            }
            lastSlider = nowNanos;
        }
        try {
            platform.sounds().play(sound.event, Sounds.Channel.UI, sound.volume, 1f);
        } catch (UnsupportedOperationException e) {
            // Versions whose adapter has no sounds yet throw this; asking again every click would only repeat it.
            unsupported = true;
            LOGGER.info("GUI sounds are off for this session: {}", e.getMessage());
        }
    }

    /** Forgets the platform and the session's state, for tests. */
    static void reset() {
        platform = null;
        enabled = () -> false;
        unsupported = false;
        lastSlider = Long.MIN_VALUE;
    }
}
