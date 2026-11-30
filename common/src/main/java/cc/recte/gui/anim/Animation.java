package cc.recte.gui.anim;

import java.util.function.LongSupplier;

/**
 * A value that eases toward its target over wall-clock time. Callers usually pass the wanted target every frame:
 * a new target restarts the easing from the value shown at that moment, an unchanged one lets it run on.
 */
public final class Animation {
    private final LongSupplier nanoClock;
    private double from;
    private double to;
    private long startNanos;
    private double durationNanos = 1.0;
    private Easing easing = Easing.CUBIC_OUT;

    public Animation(double value) {
        this(value, System::nanoTime);
    }

    Animation(double value, LongSupplier nanoClock) {
        this.nanoClock = nanoClock;
        this.from = value;
        this.to = value;
        this.startNanos = nanoClock.getAsLong();
    }

    public double value() {
        return from + (to - from) * easing.apply((nanoClock.getAsLong() - startNanos) / durationNanos);
    }

    public double target() {
        return to;
    }

    /** Eases toward the target with {@link Easing#CUBIC_OUT} and returns the current value. */
    public double animateTo(double target, int millis) {
        return animateTo(target, millis, Easing.CUBIC_OUT);
    }

    public double animateTo(double target, int millis, Easing easing) {
        if (target != to) {
            from = value();
            to = target;
            startNanos = nanoClock.getAsLong();
            durationNanos = Math.max(1, millis) * 1_000_000.0;
            this.easing = easing;
        }
        return value();
    }

    /** Jumps to the value with no easing. */
    public void snap(double value) {
        from = value;
        to = value;
        startNanos = nanoClock.getAsLong();
        durationNanos = 1.0;
    }

    /** True once the value has reached its target. */
    public boolean isDone() {
        return from == to || nanoClock.getAsLong() - startNanos >= durationNanos;
    }
}
