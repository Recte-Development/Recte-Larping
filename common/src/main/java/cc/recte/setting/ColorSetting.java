package cc.recte.setting;

/** An ARGB color. */
public final class ColorSetting extends Setting<Integer> {
    public ColorSetting(String name, String description, int defaultArgb) {
        super(name, description, defaultArgb);
    }

    public int argb() {
        return get();
    }
}
