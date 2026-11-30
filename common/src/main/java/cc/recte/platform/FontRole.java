package cc.recte.platform;

/**
 * A typeface and size used by the GUI. Platforms load {@code assets/recte/fonts/<file>.ttf} and must handle any
 * constant here by its file and size alone, so new constants need no platform change. The one exception is
 * {@link #MINECRAFT}, which platforms draw with the game's own font.
 */
public enum FontRole {
    REGULAR("regular", 9f),
    MEDIUM("medium", 9f),
    SEMIBOLD("semibold", 9f),
    TITLE("semibold", 16f),
    /** The reference GUI's typographic scale, in click GUI units. */
    UI_TITLE("semibold", 13f),
    UI_BRAND("semibold", 11f),
    UI_MODULE("semibold", 8.5f),
    UI_MEDIUM("medium", 8f),
    UI_BODY("regular", 7f),
    UI_SECTION("semibold", 7f),
    UI_HELP("regular", 6.5f),
    /** Main menu labels and wordmark, at the sizes the reference scales its 8-pixel faces to. */
    MENU_PRIMARY("medium", 13.2f),
    MENU_SECONDARY("medium", 12.32f),
    MENU_QUIET("medium", 11.55f),
    MENU_WORDMARK("semibold", 19.25f),
    LOADING_TITLE("semibold", 33f),
    /** The main menu's ASCII intro, in units of its 960 by 600 canvas. */
    ASCII_GLYPH("semibold", 4f),
    ASCII_TAGLINE("medium", 16f),
    ASCII_PROMPT("medium", 10f),
    /** The game's own font at its native 8-pixel size, for settings that offer it (HUD and chat fonts). */
    MINECRAFT("minecraft", 8f);

    private final String file;
    private final float size;

    FontRole(String file, float size) {
        this.file = file;
        this.size = size;
    }

    /** TTF base name under {@code assets/recte/fonts/}. */
    public String file() {
        return file;
    }

    /** Em size in GUI-scaled pixels. */
    public float size() {
        return size;
    }

    /** Drawn with the game's font instead of a TTF from Recte's assets. */
    public boolean isVanilla() {
        return this == MINECRAFT;
    }
}
