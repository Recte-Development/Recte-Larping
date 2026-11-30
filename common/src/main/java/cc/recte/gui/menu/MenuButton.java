package cc.recte.gui.menu;

import cc.recte.gui.anim.Animation;
import cc.recte.gui.render.Canvas;
import cc.recte.gui.widget.Widget;
import cc.recte.platform.FontRole;
import cc.recte.theme.Colors;

/**
 * A main menu row as the reference draws it: a bare outlined label, no box. Under the pointer the label
 * brightens, an underline grows from its center and the label leans a few pixels toward the pointer. Liquid goo
 * in the accent color swells out of the letters of the labels near the pointer, with a droplet under the pointer
 * on the nearest one; a label with keyboard focus keeps a coat of it.
 */
final class MenuButton extends Widget {
    private static final double LEAN_TAU_MILLIS = 90.0;
    /** The goo keeps moving; nothing in Recte turns motion off yet. */
    private static final boolean MOTION = true;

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
    private final GooPainter painter;
    private final Animation hover = new Animation(0.0);
    private final GooState goo = new GooState();
    private float leanX;
    private float leanY;
    private long lastFrameNanos;
    // Set by the screen before each frame.
    private boolean nearest;
    private double otherDistance = Double.POSITIVE_INFINITY;
    private boolean focused;

    MenuButton(String label, Style style, Runnable action, GooPainter painter) {
        this.label = label;
        this.style = style;
        this.action = action;
        this.painter = painter;
    }

    /**
     * What the other labels mean for this frame: whether this one is nearest the pointer, the pointer's distance
     * to the nearest other one, and whether this one has keyboard focus.
     */
    void aim(boolean nearestLabel, double otherLabelDistance, boolean keyboardFocus) {
        nearest = nearestLabel;
        otherDistance = otherLabelDistance;
        focused = keyboardFocus;
    }

    /** The pointer's distance in GUI pixels to the label's box, as the goo measures it. */
    double distanceTo(Canvas canvas, float pointX, float pointY) {
        float[] box = textBox(canvas, canvas.ellipsize(style.font, label, width - 40f));
        return GooState.distanceToBox(pointX, pointY, box[0], box[1], box[2], box[3]);
    }

    /**
     * Left, top, right and bottom of the text before it leans. The reference measures a label from 0.575 em above
     * its middle to 0.8 em below.
     */
    private float[] textBox(Canvas canvas, String text) {
        float em = style.font.size();
        float textWidth = canvas.width(style.font, text);
        float centerY = y + height / 2f;
        float left = x + (width - textWidth) / 2f;
        return new float[] {left, centerY - 0.575f * em, left + textWidth, centerY + 0.8f * em};
    }

    /** The pointer is (-1, -1) while it is not in play, as during the intro or keyboard use. */
    @Override
    public void render(Canvas canvas, float mouseX, float mouseY) {
        FontRole font = style.font;
        boolean pointerActive = mouseX >= 0f && mouseY >= 0f;
        double hovered = hover.animateTo(contains(mouseX, mouseY) ? 1.0 : 0.0, 140);
        String text = canvas.ellipsize(font, label, width - 40f);
        float[] box = textBox(canvas, text);
        float em = font.size();
        float unit = em / 8f;
        float centerY = y + height / 2f;
        double nearness = pointerActive
                ? GooState.nearness(GooState.distanceToBox(mouseX, mouseY, box[0], box[1], box[2], box[3])) : 0.0;
        lean(mouseX - (box[0] + box[2]) / 2f, mouseY - centerY, nearness);
        long now = System.nanoTime();
        goo.update(now, pointerActive, MOTION, mouseX, mouseY, box[0], box[1], box[2], box[3], nearest, otherDistance,
                unit);

        float textX = box[0] + leanX;
        float textY = centerY - canvas.lineHeight(font) / 2f + leanY;
        float clock = MOTION ? (float) (now / 1e9 % 3600.0) : 0f;
        painter.paint(canvas, font, text, textX, textY, unit, goo, focused ? 1f : 0f, clock, mouseX, mouseY);
        canvas.outlinedText(font, text, textX, textY, Colors.lerp(style.color, 0xFFF5F5F5, hovered), 0xFF000000,
                0.55f * em / 8f);
        if (hovered > 0.0) {
            float textWidth = box[2] - box[0];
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

    void press() {
        action.run();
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
