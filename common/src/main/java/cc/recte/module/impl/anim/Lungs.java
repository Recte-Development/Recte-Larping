package cc.recte.module.impl.anim;

/**
 * Yart's lungs: every tick of inhaling fills them by 1 of 200. At 150 they warn once (again after dropping below
 * 100); at 200 they collapse and refuse hits for 300 ticks, then empty. Between hits they drain by half a tick's
 * worth. A collapse also brings a 120-tick coughing fit, which waits until the hit's smoke has been blown out.
 */
public final class Lungs {
    public static final float CAPACITY = 200f;
    public static final int COLLAPSE_TICKS = 300;
    private static final float WARN_AT = 150f;
    private static final float REARM_BELOW = 100f;
    private static final int COUGH_TICKS = 120;

    /** What a tick of breathing led to. */
    public enum Change {
        NONE, WARN, COLLAPSE, RECOVERED
    }

    private float level;
    private int collapsed;
    private boolean warned;
    private int cough = -1;
    private boolean coughPending;

    /**
     * One tick. {@code hitActive} is a hit that is not blending out; {@code enabled} is the Lung Collapse setting,
     * without which nothing builds up.
     */
    public Change step(boolean inhaling, boolean hitActive, boolean enabled) {
        if (collapsed > 0) {
            if (--collapsed > 0) {
                return Change.NONE;
            }
            level = 0f;
            warned = false;
            return Change.RECOVERED;
        }
        if (!enabled) {
            level = 0f;
            warned = false;
            return Change.NONE;
        }
        if (!inhaling) {
            if (!hitActive) {
                level = Math.max(0f, level - 0.5f);
            }
            if (level < REARM_BELOW) {
                warned = false;
            }
            return Change.NONE;
        }
        level++;
        if (level >= CAPACITY) {
            collapsed = COLLAPSE_TICKS;
            coughPending = true;
            return Change.COLLAPSE;
        }
        if (!warned && level >= WARN_AT) {
            warned = true;
            return Change.WARN;
        }
        return Change.NONE;
    }

    /** Every tick after {@link #step}: the fit starts once {@code exhaled}, then runs for 120 ticks. */
    public void tickCough(boolean exhaled) {
        if (coughPending) {
            if (exhaled) {
                coughPending = false;
                cough = 0;
            }
        } else if (cough >= 0 && ++cough >= COUGH_TICKS) {
            cough = -1;
        }
    }

    public void reset() {
        level = 0f;
        collapsed = 0;
        warned = false;
        cough = -1;
        coughPending = false;
    }

    /** 0 to 1. */
    public float fullness() {
        return Math.min(1f, level / CAPACITY);
    }

    public boolean isCollapsed() {
        return collapsed > 0;
    }

    /** Ticks until hits are allowed again; 0 unless collapsed. */
    public int collapsedTicks() {
        return collapsed;
    }

    public boolean isCoughing() {
        return cough >= 0;
    }

    /** How hard the player is coughing, 0 to 1: bursts every 7 ticks that fade over the fit. */
    public float cough(float partialTicks) {
        return cough < 0 ? 0f : coughCurve(cough + partialTicks);
    }

    static float coughCurve(float time) {
        if (time < 0f || time >= COUGH_TICKS) {
            return 0f;
        }
        float phase = time % 7f;
        int burst = (int) (time / 7f);
        float pulse = (1f - (float) Math.exp(-phase * 1.2f)) * (float) Math.exp(-phase / 1.6f) * 2.66f;
        float strength = 0.75f + 0.25f * (float) Math.sin(burst * 2.3f);
        return Math.min(1f, pulse) * strength * (1f - YartProps.smoothstep(72f, 120f, time));
    }

    /** How dark red the screen goes, 0 to 1: in over 8 ticks of a collapse, out over its second half. */
    public float overlay(float partialTicks) {
        if (collapsed <= 0) {
            return 0f;
        }
        float time = COLLAPSE_TICKS - collapsed + partialTicks;
        float strength = YartProps.smoothstep(0f, 8f, time) * (1f - YartProps.smoothstep(150f, 300f, time));
        return strength * (0.6f + 0.4f * cough(partialTicks));
    }
}
