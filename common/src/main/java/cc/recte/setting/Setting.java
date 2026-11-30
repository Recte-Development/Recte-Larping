package cc.recte.setting;

import java.util.ArrayList;
import java.util.List;

/** A user-editable module value. Subclasses validate values in {@link #normalize}. */
public abstract class Setting<T> {
    private static final Condition ALWAYS = new Condition() {
        @Override
        public boolean holds() {
            return true;
        }
    };

    private final String name;
    private final String description;
    private final T defaultValue;
    private final List<Runnable> listeners = new ArrayList<Runnable>();
    private Condition visibility = ALWAYS;
    private String displayName;
    private String section = "";
    private T value;

    protected Setting(String name, String description, T defaultValue) {
        this.name = name;
        this.description = description;
        this.defaultValue = defaultValue;
        this.value = defaultValue;
    }

    /** Stable identifier, also the config key. */
    public final String name() {
        return name;
    }

    /** What the GUI shows; the name unless {@link #displayAs} gave another label. */
    public final String displayName() {
        return displayName == null ? name : displayName;
    }

    /** Shows a different label in the GUI while the config keeps the stable name. */
    public final void displayAs(String label) {
        this.displayName = label;
    }

    public final String description() {
        return description;
    }

    public final T get() {
        return value;
    }

    public final T defaultValue() {
        return defaultValue;
    }

    /** Stores the normalized value and notifies listeners if it changed. */
    public final void set(T value) {
        T normalized = normalize(value);
        if (normalized.equals(this.value)) {
            return;
        }
        this.value = normalized;
        for (Runnable listener : listeners) {
            listener.run();
        }
    }

    public final void reset() {
        set(defaultValue);
    }

    public final void onChange(Runnable listener) {
        listeners.add(listener);
    }

    /** Hides the setting in the GUI unless the condition holds, for options that depend on another setting. */
    public final Setting<T> visibleWhen(Condition condition) {
        this.visibility = condition;
        return this;
    }

    public final boolean isVisible() {
        return visibility.holds();
    }

    /**
     * Shows the setting under a section header in the GUI, like the reference's "Main hand" and "Offhand" groups;
     * consecutive settings in the same section share one header.
     */
    public final Setting<T> inSection(String title) {
        this.section = title;
        return this;
    }

    /** The section header shown above the setting, or "" for none. */
    public final String section() {
        return section;
    }

    protected T normalize(T value) {
        return value;
    }

    public interface Condition {
        boolean holds();
    }
}
