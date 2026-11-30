package cc.recte.gui.widget;

import cc.recte.gui.anim.Animation;
import cc.recte.gui.render.Canvas;
import cc.recte.gui.render.Shapes;
import cc.recte.theme.Theme;

/**
 * A clipped viewport over taller content. The owner places its children at {@code viewport top + content y -}
 * {@link #offset()}, draws them between {@link #beginClip} and {@link #endClip}, and forwards the mouse wheel. The
 * target offset stays within the content; the shown offset eases toward it.
 */
public final class ScrollContainer {
    private final int step;
    private final Animation shown = new Animation(0.0);
    private float x;
    private float y;
    private float width;
    private float height;
    private float contentHeight;
    private float target;

    /** {@code step} is the distance of one wheel notch. */
    public ScrollContainer(int step) {
        this.step = step;
    }

    public void setBounds(float x, float y, float width, float height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        target = clamp(target, height, contentHeight);
    }

    public void setContentHeight(float contentHeight) {
        this.contentHeight = contentHeight;
        target = clamp(target, height, contentHeight);
    }

    public boolean contains(float pointX, float pointY) {
        return pointX >= x && pointX < x + width && pointY >= y && pointY < y + height;
    }

    /** Scrolls by wheel notches (positive moves the content down, toward its top) if the pointer is inside. */
    public boolean mouseScrolled(float pointX, float pointY, float notches) {
        if (!contains(pointX, pointY)) {
            return false;
        }
        scrollTo(target - notches * step);
        return true;
    }

    public void scrollTo(float offset) {
        target = clamp(offset, height, contentHeight);
    }

    /** Jumps to the offset with no easing. */
    public void snapTo(float offset) {
        target = clamp(offset, height, contentHeight);
        shown.snap(target);
    }

    public float target() {
        return target;
    }

    /** The offset to draw with this frame. */
    public float offset() {
        return clamp((float) shown.animateTo(target, Theme.SCROLL_MS), height, contentHeight);
    }

    public void beginClip(Canvas canvas) {
        canvas.pushClip(x, y, width, height);
    }

    /** Ends the clip and draws the scrollbar at {@code scrollbarX} when the content overflows. */
    public void endClip(Canvas canvas, float scrollbarX) {
        canvas.popClip();
        Shapes.scrollbar(canvas, scrollbarX, y, height, contentHeight, offset());
    }

    /** {@code offset} limited to [0, content - view], or 0 when the content fits. */
    static float clamp(float offset, float view, float content) {
        return Math.max(0f, Math.min(offset, content - view));
    }
}
