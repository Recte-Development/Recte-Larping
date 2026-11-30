package cc.recte.setting;

/** A slider value, clamped to [min, max] and snapped to multiples of step from min. */
public final class NumberSetting extends Setting<Double> {
    private final double min;
    private final double max;
    private final double step;

    public NumberSetting(String name, String description, double defaultValue, double min, double max, double step) {
        super(name, description, defaultValue);
        if (!(min < max) || step <= 0) {
            throw new IllegalArgumentException(name + ": needs min < max and step > 0, got " + min + ".." + max + " step " + step);
        }
        this.min = min;
        this.max = max;
        this.step = step;
    }

    public double min() {
        return min;
    }

    public double max() {
        return max;
    }

    public double step() {
        return step;
    }

    public float floatValue() {
        return get().floatValue();
    }

    public int intValue() {
        return (int) Math.round(get());
    }

    @Override
    protected Double normalize(Double value) {
        double snapped = min + Math.round((value - min) / step) * step;
        return Math.max(min, Math.min(max, snapped));
    }
}
