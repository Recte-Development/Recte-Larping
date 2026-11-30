package cc.recte.setting;

/** Free text, cut to a maximum length. */
public final class TextSetting extends Setting<String> {
    private final int maxLength;

    public TextSetting(String name, String description, String defaultValue, int maxLength) {
        super(name, description, defaultValue);
        if (maxLength <= 0 || defaultValue.length() > maxLength) {
            throw new IllegalArgumentException(name + ": needs a positive max length that fits the default");
        }
        this.maxLength = maxLength;
    }

    public int maxLength() {
        return maxLength;
    }

    @Override
    protected String normalize(String value) {
        return value.length() > maxLength ? value.substring(0, maxLength) : value;
    }
}
