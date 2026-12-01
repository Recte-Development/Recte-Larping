package cc.recte.module.impl.overlay;

/** The movable HUD panels in drawing order: later ones draw on top and take clicks first in the HUD editor. */
public enum HudElement {
    WATERMARK("watermark", "Watermark / server / FPS", 0.015, 0.02, 0.55),
    INFO("info", "Coordinates", 0.015, 0.85, 0.7),
    MODULES("modules", "Active modules", 0.98, 0.06, 0.7),
    EFFECTS("effects", "Potions", 0.015, 0.7, 1),
    KEYBINDS("keybinds", "Keybinds", 0.015, 0.35, 0.7),
    ARMOR("armor", "Armor", 0.5, 0.9, 1),
    CROSSHAIR("crosshair", "Custom crosshair", 0.5, 0.5, 1),
    SPEED("speed", "Speed graph", 0.015, 0.55, 1),
    COOLDOWNS("cooldowns", "Cooldowns", 0.78, 0.08, 1),
    INVENTORY("inventory", "Inventory", 0.04, 0.48, 0.7),
    KEYSTROKES("keystrokes", "Keystrokes", 0.985, 0.93, 1),
    MUSIC("music", "Music", 0.5, 0.8, 0.8);

    /** The crosshair element's size in units; the crosshair is drawn at its center. */
    public static final int CROSSHAIR_SIZE = 84;

    private final String id;
    private final String displayName;
    private final double defaultX;
    private final double defaultY;
    private final double defaultScale;

    HudElement(String id, String displayName, double defaultX, double defaultY, double defaultScale) {
        this.id = id;
        this.displayName = displayName;
        this.defaultX = defaultX;
        this.defaultY = defaultY;
        this.defaultScale = defaultScale;
    }

    /** The key it is saved under. */
    public String id() {
        return id;
    }

    public String displayName() {
        return displayName;
    }

    /** Fractions of the room beside the element, as {@link HudLayout} stores positions. */
    double defaultX() {
        return defaultX;
    }

    double defaultY() {
        return defaultY;
    }

    public double defaultScale() {
        return defaultScale;
    }

    /** Null for ids this version does not know. */
    static HudElement byId(String id) {
        for (HudElement element : values()) {
            if (element.id.equals(id)) {
                return element;
            }
        }
        return null;
    }
}
