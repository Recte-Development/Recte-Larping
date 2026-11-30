package cc.recte.platform;

import cc.recte.gui.UiScreen;

/** Shows common screens inside Minecraft's screen system. */
public interface ScreenBridge {
    /**
     * Shows the screen, replacing the current one. The platform calls {@link UiScreen#resize} before the first
     * frame and whenever the window's scaled size changes, and suppresses vanilla background drawing.
     */
    void open(UiScreen screen);

    /** Closes the shown common screen and returns to the screen that was open before it, or to the game. */
    void close();

    /** Opens the vanilla screen with the current screen as its parent, so leaving it comes back here. */
    void openVanilla(VanillaScreen screen);

    boolean supports(VanillaScreen screen);

    void quitGame();

    /** True while a world or server is loaded. */
    boolean isInWorld();
}
