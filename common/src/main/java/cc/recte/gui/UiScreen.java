package cc.recte.gui;

import cc.recte.platform.Renderer;

/**
 * A Minecraft-independent screen. Platforms forward input and frames to it through their own screen class;
 * coordinates are GUI-scaled pixels and keys are {@link cc.recte.platform.Keys} codes. Input methods return true
 * when they consumed the event.
 */
public abstract class UiScreen {
    protected int width;
    protected int height;

    /** Called by the platform before the first frame and on every scaled-size change. */
    public final void resize(int width, int height) {
        this.width = width;
        this.height = height;
        init();
    }

    protected void init() {
    }

    public abstract void render(Renderer renderer, float mouseX, float mouseY, float partialTicks);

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

    /** Escape arrives here first; if it is not consumed and {@link #closesOnEscape} holds, the platform closes. */
    public boolean keyPressed(int key) {
        return false;
    }

    public boolean charTyped(char character) {
        return false;
    }

    public boolean closesOnEscape() {
        return true;
    }

    public boolean pausesGame() {
        return false;
    }

    /** Called once when the screen stops being shown. */
    public void removed() {
    }
}
