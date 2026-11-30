package cc.recte.gui.widget;

import cc.recte.gui.render.Canvas;

/**
 * A rectangle that draws itself and takes input. Its owner sets the bounds each frame and forwards events in the
 * same coordinates; input methods return true when they consumed the event.
 */
public abstract class Widget {
    protected float x;
    protected float y;
    protected float width;
    protected float height;

    public void setBounds(float x, float y, float width, float height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    public final float x() {
        return x;
    }

    public final float y() {
        return y;
    }

    public final float width() {
        return width;
    }

    public final float height() {
        return height;
    }

    public boolean contains(float pointX, float pointY) {
        return pointX >= x && pointX < x + width && pointY >= y && pointY < y + height;
    }

    public abstract void render(Canvas canvas, float mouseX, float mouseY);

    /** Buttons: 0 left, 1 right, 2 middle. */
    public boolean mouseClicked(float mouseX, float mouseY, int button) {
        return false;
    }

    public boolean mouseReleased(float mouseX, float mouseY, int button) {
        return false;
    }

    /** Positive amounts scroll up, one unit per wheel notch. */
    public boolean mouseScrolled(float mouseX, float mouseY, float amount) {
        return false;
    }

    public boolean keyPressed(int key) {
        return false;
    }

    public boolean charTyped(char character) {
        return false;
    }

    /**
     * True while a popup (a dropdown or picker) is open. Owners draw it after every other widget with
     * {@link #renderPopup} and offer it input first.
     */
    public boolean hasPopup() {
        return false;
    }

    public void renderPopup(Canvas canvas, float mouseX, float mouseY) {
    }

    public void closePopup() {
    }

    /** True while every key belongs to this widget, as for a focused text field or a listening keybind button. */
    public boolean capturesKeyboard() {
        return false;
    }

    /** Gives up keyboard focus, as when the user clicks elsewhere. */
    public void blur() {
    }

    /** Text for the help line while the pointer is over the widget. */
    public String help() {
        return "";
    }
}
