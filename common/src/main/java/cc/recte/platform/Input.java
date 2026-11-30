package cc.recte.platform;

/** Keyboard state and clipboard. Keys use {@link Keys} codes on every version. */
public interface Input {
    boolean isKeyDown(int key);

    String clipboard();

    void setClipboard(String text);
}
