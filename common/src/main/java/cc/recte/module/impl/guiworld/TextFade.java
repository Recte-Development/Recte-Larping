package cc.recte.module.impl.guiworld;

import cc.recte.gui.anim.Easing;

import java.util.Arrays;

/**
 * Typed text easing in: characters that appear since the last update rise 3 pixels into place and fade up from
 * 40% over 180 ms, the rest stay put. Indices are UTF-16 positions in the text.
 */
public final class TextFade {
    private static final long SETTLED = Long.MIN_VALUE;
    private static final double DURATION_NANOS = 180_000_000.0;

    private String text = "";
    private long[] typedAt = new long[0];
    private long nowNanos;

    /** Diffs the text against the last update; with {@code animate} off everything new shows settled. */
    public void update(String newText, long nowNanos, boolean animate) {
        this.nowNanos = nowNanos;
        if (!animate) {
            if (!newText.equals(text)) {
                typedAt = new long[newText.length()];
            }
            text = newText;
            Arrays.fill(typedAt, SETTLED);
            return;
        }
        if (newText.equals(text)) {
            return;
        }
        int start = 0;
        while (start < text.length() && start < newText.length() && text.codePointAt(start) == newText.codePointAt(start)) {
            start += Character.charCount(newText.codePointAt(start));
        }
        int oldEnd = text.length();
        int newEnd = newText.length();
        while (oldEnd > start && newEnd > start && text.codePointBefore(oldEnd) == newText.codePointBefore(newEnd)) {
            oldEnd -= Character.charCount(text.codePointBefore(oldEnd));
            newEnd -= Character.charCount(newText.codePointBefore(newEnd));
        }
        long[] stamps = new long[newText.length()];
        System.arraycopy(typedAt, 0, stamps, 0, start);
        Arrays.fill(stamps, start, newEnd, nowNanos);
        System.arraycopy(typedAt, oldEnd, stamps, newEnd, text.length() - oldEnd);
        text = newText;
        typedAt = stamps;
    }

    /** From 0 when the character was typed to 1 once it has settled. */
    public double progress(int index) {
        if (index < 0 || index >= typedAt.length || typedAt[index] == SETTLED) {
            return 1.0;
        }
        return Easing.CUBIC_OUT.apply((nowNanos - typedAt[index]) / DURATION_NANOS);
    }

    /** How far below its place the character is drawn, in GUI pixels. */
    public double offset(int index) {
        return 3.0 * (1.0 - progress(index));
    }

    /** The color with the character's fade applied; a zero alpha counts as opaque, as Minecraft's text colors do. */
    public int fade(int argb, int index) {
        int alpha = argb >>> 24;
        if (alpha == 0) {
            alpha = 255;
        }
        return argb & 0xFFFFFF | (int) Math.round(alpha * (0.4 + 0.6 * progress(index))) << 24;
    }

    /** True while any character is still easing in. */
    public boolean isAnimating() {
        for (int i = 0; i < typedAt.length; i++) {
            if (progress(i) < 1.0) {
                return true;
            }
        }
        return false;
    }
}
