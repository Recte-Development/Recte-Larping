package cc.recte.platform;

/**
 * A typeface and size used by the GUI. Platforms load {@code assets/recte/fonts/<file>.ttf} and must handle any
 * constant here by its file and size alone, so new constants need no platform change.
 */
public enum FontRole {
    REGULAR("regular", 9f),
    MEDIUM("medium", 9f),
    SEMIBOLD("semibold", 9f),
    TITLE("semibold", 16f);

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
}
