package cc.recte.setting;

/** A key as a {@link cc.recte.platform.Keys} code; {@link cc.recte.platform.Keys#NONE} when unbound. */
public final class KeySetting extends Setting<Integer> {
    public KeySetting(String name, String description, int defaultKey) {
        super(name, description, defaultKey);
    }

    public int key() {
        return get();
    }
}
