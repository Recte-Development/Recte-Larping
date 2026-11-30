package cc.recte.gui.click;

import cc.recte.gui.render.Canvas;

/** A sidebar destination that takes the place of the module list, such as the configs. Coordinates are units. */
interface Page {
    void render(Canvas canvas, float left, float top, float right, float bottom, float mouseX, float mouseY);

    boolean mouseClicked(float mouseX, float mouseY, int button);

    void mouseReleased(float mouseX, float mouseY, int button);

    boolean mouseScrolled(float mouseX, float mouseY, float amount);

    /** Escape comes here first, so a page can close its own dialog before the GUI closes. */
    boolean keyPressed(int key);

    boolean charTyped(char character);

    boolean capturesKeyboard();

    /** The help line: what the control under the pointer does, or the page's last status; empty for none. */
    String help(float mouseX, float mouseY);

    /** Whether {@link #help} is an error, drawn in {@link cc.recte.theme.Theme#DANGER}. */
    boolean helpIsError();

    /** The page is shown: read again what it lists. */
    void enter();

    /** The page is left: drop focus and open dialogs. */
    void leave();
}
