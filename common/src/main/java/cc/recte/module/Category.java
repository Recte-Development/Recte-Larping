package cc.recte.module;

/** The click GUI tabs. */
public enum Category {
    VISUALS("Visuals"),
    COSMETICS("Cosmetics");

    private final String displayName;

    Category(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
