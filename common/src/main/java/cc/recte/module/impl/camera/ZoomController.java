package cc.recte.module.impl.camera;

/**
 * Zoom state: whether the key holds or toggles it on, the magnification the wheel adjusts, and the view scale that
 * eases toward 1 / magnification. Times are {@link System#nanoTime} values.
 */
public final class ZoomController {
    public static final double MAX_ZOOM = 16;
    /** ln(100): an exponential ease covers 99 percent of the way in the transition time. */
    private static final double SETTLE = Math.log(100);
    /** Longer gaps between frames (a hitch, a paused game) count as this, so the ease does not jump. */
    private static final double MAX_FRAME_SECONDS = 0.05;
    private static final double WHEEL_STEP = 1.2;

    private boolean suppressed;
    private boolean keyWasDown;
    private boolean toggled;
    private boolean active;
    private double baseZoom = Double.NaN;
    private double zoom = 4;
    private double scale = 1;
    private long lastFrameNanos;

    /**
     * Drops the zoom at once. With suppress, a key that is still down must be released before it zooms again, so
     * a key held while a screen closes does not zoom.
     */
    public void reset(boolean suppress) {
        suppressed = suppress;
        keyWasDown = suppress;
        toggled = false;
        active = false;
        baseZoom = Double.NaN;
        scale = 1;
        lastFrameNanos = 0;
    }

    /**
     * Reads the key: in hold mode the zoom lasts while it is down, otherwise each press toggles it. A changed
     * magnification setting replaces the wheel adjustment; ending a zoom drops the adjustment unless remembered.
     */
    public void update(boolean keyDown, boolean hold, double magnification, boolean rememberMagnification) {
        double clamped = clampZoom(magnification);
        if (baseZoom != clamped) {
            baseZoom = clamped;
            zoom = clamped;
        }
        if (!keyDown) {
            suppressed = false;
        }
        if (suppressed) {
            keyWasDown = keyDown;
            active = false;
            return;
        }
        boolean pressed = keyDown && !keyWasDown;
        if (!hold && pressed) {
            toggled = !toggled;
        }
        boolean zoomed = hold ? keyDown : toggled;
        if (!zoomed && active && !rememberMagnification) {
            zoom = baseZoom;
        }
        active = zoomed;
        keyWasDown = keyDown;
    }

    /** Multiplies the magnification by 1.2 per notch while zoomed; returns whether the wheel was used. */
    public boolean applyScroll(double notches) {
        if (!active || Double.isNaN(notches) || Double.isInfinite(notches) || notches == 0) {
            return false;
        }
        zoom = clampZoom(zoom * Math.pow(WHEEL_STEP, Math.max(-8, Math.min(8, notches))));
        return true;
    }

    /**
     * Moves the view scale toward its target and returns it. Without smoothing, or with no transition time, the
     * scale jumps there.
     */
    public double advanceScale(long nanos, double transitionSeconds, boolean smooth) {
        double target = active ? 1 / zoom : 1;
        if (!smooth || !(transitionSeconds > 0) || Double.isInfinite(transitionSeconds)) {
            scale = target;
        } else if (lastFrameNanos != 0 && nanos > lastFrameNanos) {
            double seconds = Math.min((nanos - lastFrameNanos) * 1e-9, MAX_FRAME_SECONDS);
            scale += (target - scale) * -Math.expm1(-SETTLE * seconds / transitionSeconds);
            if (Math.abs(target - scale) < 1e-4) {
                scale = target;
            }
        }
        lastFrameNanos = nanos;
        return scale;
    }

    public boolean isActive() {
        return active;
    }

    /** The factor the view's tangent and the mouse speed are multiplied by: 1 unzoomed, 1 / magnification zoomed. */
    public double scale() {
        return scale;
    }

    /** The magnification, after wheel adjustment. */
    public double zoom() {
        return zoom;
    }

    /** Magnification limited to 1..16; 4 for values that are not numbers. */
    public static double clampZoom(double magnification) {
        if (Double.isNaN(magnification) || Double.isInfinite(magnification)) {
            return 4;
        }
        return Math.max(1, Math.min(MAX_ZOOM, magnification));
    }

    /**
     * The field of view that magnifies by 1 / scale: the tangent of the half angle shrinks by scale, as an optical
     * zoom does, rather than the angle itself. Degrees in and out; at least 1.
     */
    public static float scaleFov(float fovDegrees, double scale) {
        if (Float.isNaN(fovDegrees) || Float.isInfinite(fovDegrees) || fovDegrees <= 0) {
            return fovDegrees;
        }
        double fov = Math.max(1, Math.min(179, fovDegrees));
        double factor = Double.isNaN(scale) || Double.isInfinite(scale) ? 1 : Math.max(1 / MAX_ZOOM, Math.min(1, scale));
        if (factor == 1) {
            return fovDegrees;
        }
        return (float) Math.max(1, Math.toDegrees(2 * Math.atan(Math.tan(Math.toRadians(fov) * 0.5) * factor)));
    }
}
