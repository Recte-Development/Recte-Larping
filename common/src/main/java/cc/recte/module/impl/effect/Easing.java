package cc.recte.module.impl.effect;

/** Shaping functions on 0..1 shared by the effects. */
public final class Easing {
    private Easing() {
    }

    public static float clamp01(float x) {
        return x < 0f ? 0f : x > 1f ? 1f : x;
    }

    /** Smoothstep of {@code x} clamped to 0..1: x^2 (3 - 2x). */
    public static float smooth(float x) {
        float t = clamp01(x);
        return t * t * (3f - 2f * t);
    }

    /** 1 - (1 - t)^power, with t clamped: fast start, slow finish. */
    public static float out(float t, float power) {
        return 1f - (float) Math.pow(1f - clamp01(t), power);
    }

    /** Rises from 0 over {@code fadeIn} of the life and falls to 0 over the last {@code fadeOut}, both smoothed. */
    public static float envelope(float t, float fadeIn, float fadeOut) {
        return smooth(Math.min(t / fadeIn, 1f)) * smooth(Math.min((1f - t) / fadeOut, 1f));
    }
}
