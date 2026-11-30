package cc.recte.platform;

import java.nio.file.Path;

/** What a Minecraft version provides to common code. One instance per game session. */
public interface Platform {
    /** For example "1.8.9" or "1.21.11". */
    String minecraftVersion();

    /** {@code <game dir>/config/recte}, created by the platform before {@code Recte.init}. */
    Path configDir();

    Fonts fonts();

    Textures textures();

    Input input();

    ScreenBridge screens();

    /** Frames rendered in the last second, as Minecraft counts them. */
    int fps();

    /** Framebuffer pixels per GUI pixel: Minecraft's current GUI scale. */
    float guiScale();

    /** The key currently bound to the click GUI keybind (a {@link Keys} code), so the GUI can close on it too. */
    int clickGuiKey();

    default Sounds sounds() {
        throw new UnsupportedOperationException(getClass().getName() + " has no sounds yet");
    }

    /** Opens the folder in the system file manager. */
    default void openFolder(Path folder) {
        throw new UnsupportedOperationException(getClass().getName() + " cannot open folders yet");
    }

    /** The local player, or null while no world is loaded. */
    default PlayerView player() {
        throw new UnsupportedOperationException(getClass().getName() + " has no player view yet");
    }
}
