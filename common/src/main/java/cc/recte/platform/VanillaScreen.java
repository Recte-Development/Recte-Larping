package cc.recte.platform;

/** Minecraft screens the Recte main menu links to. */
public enum VanillaScreen {
    SINGLEPLAYER,
    MULTIPLAYER,
    OPTIONS,
    LANGUAGE,
    /** Forge's mod list. Fabric has none without Mod Menu, see {@link ScreenBridge#supports}. */
    MOD_LIST
}
