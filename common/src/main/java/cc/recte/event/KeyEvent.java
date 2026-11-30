package cc.recte.event;

/**
 * Posted by {@link cc.recte.Recte#onKey} for every key press and release while no screen is open, after module
 * keybinds were handled. Keys without a {@link cc.recte.platform.Keys} code are not posted.
 */
public final class KeyEvent {
    private final int key;
    private final boolean pressed;

    public KeyEvent(int key, boolean pressed) {
        this.key = key;
        this.pressed = pressed;
    }

    /** A {@link cc.recte.platform.Keys} code. */
    public int key() {
        return key;
    }

    public boolean isPressed() {
        return pressed;
    }
}
