package cc.recte.setting;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** One of a fixed list of options. Unknown values fall back to the default. */
public final class ModeSetting extends Setting<String> {
    private final List<String> options;

    public ModeSetting(String name, String description, String defaultValue, String... options) {
        super(name, description, defaultValue);
        this.options = Collections.unmodifiableList(Arrays.asList(options));
        if (!this.options.contains(defaultValue)) {
            throw new IllegalArgumentException(name + ": default " + defaultValue + " is not one of " + this.options);
        }
    }

    public List<String> options() {
        return options;
    }

    public boolean is(String option) {
        return get().equals(option);
    }

    @Override
    protected String normalize(String value) {
        return options.contains(value) ? value : defaultValue();
    }
}
