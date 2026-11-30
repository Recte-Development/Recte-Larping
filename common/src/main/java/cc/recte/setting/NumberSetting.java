package cc.recte.setting;

import java.math.BigDecimal;

/** A slider value, clamped to [min, max] and snapped to multiples of step from min. */
public final class NumberSetting extends Setting<Double> {
    private final double min;
    private final double max;
    private final double step;
    private boolean percent;
    private String suffix = "";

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

    /** The GUI shows the value as a percentage of 1 (0.25 as "25%"); the stored value is unchanged. */
    public NumberSetting displayAsPercent() {
        this.percent = true;
        return this;
    }

    public boolean isPercent() {
        return percent;
    }

    /** A unit the GUI appends to the value, for example "s" or " blocks". */
    public NumberSetting suffix(String suffix) {
        this.suffix = suffix;
        return this;
    }

    public String suffix() {
        return suffix;
    }

    @Override
    protected Double normalize(Double value) {
        long steps = Math.round((value - min) / step);
        // Decimal arithmetic, so a step of 0.1 gives 0.3 rather than 0.30000000000000004.
        double snapped = BigDecimal.valueOf(min)
                .add(BigDecimal.valueOf(step).multiply(BigDecimal.valueOf(steps)))
                .doubleValue();
        return Math.max(min, Math.min(max, snapped));
    }
}
