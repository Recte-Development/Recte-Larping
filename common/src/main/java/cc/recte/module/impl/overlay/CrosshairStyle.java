package cc.recte.module.impl.overlay;

/** The vector crosshair shapes, by the label the Style setting stores. */
public enum CrosshairStyle {
    CROSS("Cross"),
    DOT("Dot"),
    HEART("Heart"),
    STAR("Star"),
    CROWN("Crown");

    private final String label;

    CrosshairStyle(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static String[] labels() {
        CrosshairStyle[] styles = values();
        String[] labels = new String[styles.length];
        for (int i = 0; i < styles.length; i++) {
            labels[i] = styles[i].label;
        }
        return labels;
    }

    /** Throws {@link IllegalArgumentException} for a label no style has. */
    public static CrosshairStyle byLabel(String label) {
        for (CrosshairStyle style : values()) {
            if (style.label.equals(label)) {
                return style;
            }
        }
        throw new IllegalArgumentException("Unknown crosshair style " + label);
    }
}
