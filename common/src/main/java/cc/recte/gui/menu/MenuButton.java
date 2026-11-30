package cc.recte.gui.menu;

import cc.recte.gui.anim.Animation;
import cc.recte.gui.anim.Easing;
import cc.recte.gui.render.Canvas;
import cc.recte.gui.widget.Widget;
import cc.recte.platform.FontRole;
import cc.recte.theme.Colors;
import cc.recte.theme.Theme;

/**
 * A main menu row as the reference draws it: a bare outlined label, no box. Under the pointer the label
 * brightens, an underline grows from its center, the label leans a few pixels toward the pointer, and the letters
 * nearest the pointer glow. The reference's liquid "goo" highlight needs a shader; this is the soft per-letter
 * glow it falls back to without one.
 */
final class MenuButton extends Widget {
    /** Pointer distance at which the lean and the glow begin. */
    private static final double REACH = 56.0;
    private static final double LEAN_TAU_MILLIS = 90.0;

    enum Style {
        PRIMARY(FontRole.MENU_PRIMARY, 0xFFDEDEDE),
        SECONDARY(FontRole.MENU_SECONDARY, 0xFFAAAAAA),
        QUIET(FontRole.MENU_QUIET, 0xFF9C9C9C);

        final FontRole font;
        final int color;

        Style(FontRole font, int color) {
            this.font = font;
            this.color = color;
        }
    }

    private final String label;
    private final Style style;
    private final Runnable action;
    private final Animation hover = new Animation(0.0);
    private float leanX;
    private float leanY;
    private long lastFrameNanos;

    MenuButton(String label, Style style, Runnable action) {
        this.label = label;
        this.style = style;
        this.action = action;
    }

    @Override
    public void render(Canvas canvas, float mouseX, float mouseY) {
        FontRole font = style.font;
        double hovered = hover.animateTo(contains(mouseX, mouseY) ? 1.0 : 0.0, 140);
        String text = canvas.ellipsize(font, label, width - 40f);
        float textWidth = canvas.width(font, text);
        float em = font.size();
        float centerY = y + height / 2f;
        float left = x + (width - textWidth) / 2f;
        // The label's box as the reference measures it: from 0.575 em above its middle to 0.8 em below.
        float boxTop = centerY - 0.575f * em;
        float boxBottom = centerY + 0.8f * em;
        double nearness = smoothstep(1.0 - distanceToBox(mouseX, mouseY, left, boxTop, left + textWidth, boxBottom) / REACH);
        lean(mouseX - (left + textWidth / 2f), mouseY - centerY, nearness);

        float textX = left + leanX;
        float textY = centerY - canvas.lineHeight(font) / 2f + leanY;
        glowLetters(canvas, text, textX, textY, centerY + leanY, mouseX, mouseY);
        canvas.outlinedText(font, text, textX, textY, Colors.lerp(style.color, 0xFFF5F5F5, hovered), 0xFF000000,
                0.55f * em / 8f);
        if (hovered > 0.0) {
            float underlineWidth = (float) (textWidth * hovered);
            float underlineY = (float) Math.floor(Math.min(centerY + leanY + 0.7f * em, y + height - 1f));
            canvas.rect(x + width / 2f + leanX - underlineWidth / 2f, underlineY, underlineWidth, 1f,
                    Colors.withAlpha(0xFFD0D0D0, 0.65 * hovered));
        }
    }

    /** Eases the label toward the pointer: up to three pixels, less vertically, only while the pointer is near. */
    private void lean(float towardX, float towardY, double nearness) {
        double distance = Math.hypot(towardX, towardY);
        float targetX = 0f;
        float targetY = 0f;
        if (nearness > 0.0 && distance > 0.001) {
            double magnitude = 3.0 * nearness * Math.min(1.0, distance / 24.0);
            targetX = (float) (towardX / distance * magnitude);
            targetY = (float) (towardY / distance * magnitude * 0.6);
        }
        long now = System.nanoTime();
        float follow = lastFrameNanos == 0L ? 1f
                : (float) (1.0 - Math.exp(-(now - lastFrameNanos) / 1e6 / LEAN_TAU_MILLIS));
        lastFrameNanos = now;
        leanX += (targetX - leanX) * follow;
        leanY += (targetY - leanY) * follow;
        if (targetX == 0f && targetY == 0f && Math.abs(leanX) < 0.01f && Math.abs(leanY) < 0.01f) {
            leanX = leanY = 0f;
        }
    }

    /** Each letter near the pointer gets a soft halo in the accent color, stronger the nearer it is. */
    private void glowLetters(Canvas canvas, String text, float textX, float textY, float centerY, float mouseX,
                             float mouseY) {
        FontRole font = style.font;
        float radius = 2.6f * font.size() / 8f;
        float advance = 0f;
        for (int i = 0; i < text.length(); ) {
            int end = text.offsetByCodePoints(i, 1);
            String letter = text.substring(i, end);
            float letterWidth = canvas.width(font, letter);
            double strength = smoothstep(1.0 - Math.hypot(mouseX - (textX + advance + letterWidth / 2f), mouseY - centerY)
                    / REACH);
            if (strength > 0.01 && !letter.trim().isEmpty()) {
                int halo = Colors.withAlpha(Theme.ACCENT, 0.07 * strength);
                for (int k = 0; k < 12; k++) {
                    double angle = k * Math.PI / 6.0;
                    float ring = k % 2 == 0 ? radius : radius * 0.5f;
                    canvas.text(font, letter, textX + advance + (float) Math.cos(angle) * ring,
                            textY + (float) Math.sin(angle) * ring, halo);
                }
            }
            advance += letterWidth;
            i = end;
        }
    }

    private static double distanceToBox(float pointX, float pointY, float left, float top, float right, float bottom) {
        double dx = Math.max(0.0, Math.max(left - pointX, pointX - right));
        double dy = Math.max(0.0, Math.max(top - pointY, pointY - bottom));
        return Math.hypot(dx, dy);
    }

    private static double smoothstep(double t) {
        return Easing.SMOOTHSTEP.apply(t);
    }

    @Override
    public boolean mouseClicked(float mouseX, float mouseY, int button) {
        if (button != 0 || !contains(mouseX, mouseY)) {
            return false;
        }
        action.run();
        return true;
    }
}
