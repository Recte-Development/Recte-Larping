package cc.recte.setting;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** One of a list of options. Unknown values fall back to the default. */
public final class ModeSetting extends Setting<String> {
    private final Map<String, String> labels = new HashMap<String, String>();
    private final Map<String, String> aliases = new HashMap<String, String>();
    private final Map<String, String> icons = new HashMap<String, String>();
    private List<String> options;

    public ModeSetting(String name, String description, String defaultValue, String... options) {
        super(name, description, defaultValue);
        this.options = checked(name, defaultValue, Arrays.asList(options));
    }

    private static List<String> checked(String name, String defaultValue, List<String> options) {
        if (!options.contains(defaultValue)) {
            throw new IllegalArgumentException(name + ": default " + defaultValue + " is not one of " + options);
        }
        return Collections.unmodifiableList(new ArrayList<String>(options));
    }

    public List<String> options() {
        return options;
    }

    /**
     * Replaces the options, for lists found at runtime (files in a folder). The default must stay among them; a
     * current value that is no longer offered falls back to it.
     */
    public void setOptions(List<String> options) {
        this.options = checked(name(), defaultValue(), options);
        set(get());
    }

    /** What the GUI shows for an option; the option itself unless {@link #labelOption} gave another label. */
    public String optionLabel(String option) {
        String label = labels.get(option);
        return label == null ? option : label;
    }

    /** Shows a different label for an option while the config keeps the option's stable name. */
    public ModeSetting labelOption(String option, String label) {
        labels.put(option, label);
        return this;
    }

    /** Shows a texture next to the option in the GUI's option list, as the reference's emote slots do. */
    public ModeSetting iconOption(String option, String texturePath) {
        icons.put(option, texturePath);
        return this;
    }

    /** The texture path given to {@link #iconOption} for the option, or null when it has none. */
    public String optionIcon(String option) {
        return icons.get(option);
    }

    /** Reads an old option name, as saved before the option was renamed, as the option it became. */
    public ModeSetting aliasOption(String oldName, String option) {
        if (!options.contains(option)) {
            throw new IllegalArgumentException(name() + ": alias target " + option + " is not one of " + options);
        }
        aliases.put(oldName, option);
        return this;
    }

    public boolean is(String option) {
        return get().equals(option);
    }

    @Override
    protected String normalize(String value) {
        if (options.contains(value)) {
            return value;
        }
        String renamed = aliases.get(value);
        return renamed != null && options.contains(renamed) ? renamed : defaultValue();
    }
}
