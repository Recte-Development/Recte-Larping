package cc.recte.module.impl.overlay;

/** The crosshair styles, in the reference's order, by the label the Style setting stores. */
public enum CrosshairStyle {
    STAR_OF_DAVID("Star of David"),
    SIXTY_SEVEN("67"),
    DRAW_YOUR_OWN("Draw Your Own"),
    CROSS("Cross"),
    DOT("Dot"),
    HEART("Heart"),
    STAR("Star"),
    CROWN("Crown"),
    /** A picture the user imports, drawn in its own colors. */
    IMAGE("Tung Tung");

    private final String label;

    CrosshairStyle(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** Line styles, whose width is the Thickness setting snapped to whole screen pixels. */
    public boolean hasLineWidth() {
        return this == STAR_OF_DAVID || this == CROSS;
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
