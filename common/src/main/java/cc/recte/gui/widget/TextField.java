package cc.recte.gui.widget;

import cc.recte.gui.anim.Animation;
import cc.recte.gui.render.Canvas;
import cc.recte.gui.render.Icons;
import cc.recte.gui.render.Shapes;
import cc.recte.platform.FontRole;
import cc.recte.platform.Fonts;
import cc.recte.platform.Input;
import cc.recte.platform.Keys;
import cc.recte.theme.Colors;
import cc.recte.theme.Theme;

import java.util.function.Consumer;

/**
 * A single-line text box with a caret, mouse and Shift selection, and Ctrl+A/C/V/X (Cmd on macOS) through the
 * platform clipboard. Positions are char indices that never split a surrogate pair.
 */
public final class TextField extends Widget {
    private static final FontRole FONT = FontRole.UI_MEDIUM;
    private static final long BLINK_NANOS = 300_000_000L;
    private static final int LEFT_SUPER = Keys.byName("LEFT_SUPER");
    private static final int RIGHT_SUPER = Keys.byName("RIGHT_SUPER");

    private final Input input;
    private final Fonts fonts;
    private final String placeholder;
    private final boolean searchIcon;
    private final int maxLength;
    private final Animation focusAnimation = new Animation(0.0);
    private Consumer<String> onChange = text -> {
    };
    private Runnable onEnter = () -> {
    };
    private String text = "";
    private int caret;
    private int anchor;
    private boolean focused;
    private boolean selecting;
    private float scroll;
    private long focusedAt;
    private char pendingHighSurrogate;

    public TextField(Input input, Fonts fonts, String placeholder, boolean searchIcon, int maxLength) {
        this.input = input;
        this.fonts = fonts;
        this.placeholder = placeholder;
        this.searchIcon = searchIcon;
        this.maxLength = maxLength;
    }

    /** Called with the new text after every edit by the user. */
    public void setOnChange(Consumer<String> onChange) {
        this.onChange = onChange;
    }

    public void setOnEnter(Runnable onEnter) {
        this.onEnter = onEnter;
    }

    public String text() {
        return text;
    }

    /** Replaces the text without notifying the change listener; the caret moves to the end. */
    public void setText(String text) {
        this.text = text.length() > maxLength ? text.substring(0, maxLength) : text;
        caret = anchor = this.text.length();
        scroll = 0f;
    }

    public boolean isFocused() {
        return focused;
    }

    public void focus() {
        if (!focused) {
            focused = true;
            focusedAt = System.nanoTime();
        }
    }

    @Override
    public void blur() {
        focused = false;
        selecting = false;
        anchor = caret;
    }

    @Override
    public boolean capturesKeyboard() {
        return focused;
    }

    public void selectAll() {
        anchor = 0;
        caret = text.length();
    }

    private float innerX() {
        return x + (searchIcon ? 26f : 6f);
    }

    private float innerWidth() {
        return Math.max(1f, x + width - 6f - innerX());
    }

    @Override
    public void render(Canvas canvas, float mouseX, float mouseY) {
        double focus = focusAnimation.animateTo(focused ? 1.0 : 0.0, Theme.SWITCH_MS);
        Shapes.field(canvas, x, y, width, height, focus);
        if (searchIcon) {
            Icons.search(canvas, x + 9f, y + (height - 12f) / 2f, 12f,
                    Colors.lerp(Theme.TEXT_MUTED, Theme.TEXT, 0.6 * focus));
        }
        if (selecting) {
            caret = indexAt(mouseX);
        }
        float caretX = canvas.width(FONT, text.substring(0, caret));
        float innerWidth = innerWidth();
        if (caretX - scroll > innerWidth - 1f) {
            scroll = caretX - innerWidth + 1f;
        } else if (caretX < scroll) {
            scroll = caretX;
        }
        scroll = Math.max(0f, Math.min(scroll, Math.max(0f, canvas.width(FONT, text) - innerWidth + 1f)));

        float textX = innerX() - scroll;
        float textY = y + (height - canvas.lineHeight(FONT)) / 2f;
        canvas.pushClip(innerX(), y, innerWidth, height);
        if (text.isEmpty()) {
            canvas.text(FONT, placeholder, innerX(), textY, Theme.TEXT_MUTED);
        } else {
            if (focused && anchor != caret) {
                float from = canvas.width(FONT, text.substring(0, Math.min(anchor, caret)));
                float to = canvas.width(FONT, text.substring(0, Math.max(anchor, caret)));
                canvas.rect(textX + from, textY, to - from, canvas.lineHeight(FONT),
                        Colors.withAlpha(Theme.accent(), 0.3));
            }
            canvas.text(FONT, text, textX, textY, Theme.TEXT);
        }
        if (focused && (System.nanoTime() - focusedAt) / BLINK_NANOS % 2 == 0) {
            canvas.rect(textX + caretX, y + (height - 9f) / 2f, 1f, 9f, Theme.TEXT);
        }
        canvas.popClip();
    }

    /** The caret position nearest to the pointer. */
    private int indexAt(float mouseX) {
        float target = mouseX - innerX() + scroll;
        int index = 0;
        float previous = 0f;
        while (index < text.length()) {
            int next = text.offsetByCodePoints(index, 1);
            float advance = fonts.width(FONT, text.substring(0, next));
            if (target < (previous + advance) / 2f) {
                return index;
            }
            index = next;
            previous = advance;
        }
        return text.length();
    }

    @Override
    public boolean mouseClicked(float mouseX, float mouseY, int button) {
        if (button != 0 || !contains(mouseX, mouseY)) {
            if (focused && button == 0) {
                blur();
            }
            return false;
        }
        focus();
        caret = indexAt(mouseX);
        if (!shiftDown()) {
            anchor = caret;
        }
        selecting = true;
        focusedAt = System.nanoTime();
        return true;
    }

    @Override
    public boolean mouseReleased(float mouseX, float mouseY, int button) {
        boolean wasSelecting = selecting;
        selecting = false;
        return wasSelecting;
    }

    @Override
    public boolean keyPressed(int key) {
        if (!focused) {
            return false;
        }
        boolean shift = shiftDown();
        boolean command = commandDown();
        focusedAt = System.nanoTime();
        if (command && key == Keys.A) {
            selectAll();
        } else if (command && key == Keys.C) {
            copySelection();
        } else if (command && key == Keys.X) {
            copySelection();
            replaceSelection("");
        } else if (command && key == Keys.V) {
            replaceSelection(printable(input.clipboard()));
        } else if (key == Keys.BACKSPACE) {
            if (anchor == caret && caret > 0) {
                anchor = text.offsetByCodePoints(caret, -1);
            }
            replaceSelection("");
        } else if (key == Keys.DELETE) {
            if (anchor == caret && caret < text.length()) {
                anchor = text.offsetByCodePoints(caret, 1);
            }
            replaceSelection("");
        } else if (key == Keys.LEFT) {
            moveCaret(anchor != caret && !shift ? Math.min(anchor, caret)
                    : caret > 0 ? text.offsetByCodePoints(caret, -1) : 0, shift);
        } else if (key == Keys.RIGHT) {
            moveCaret(anchor != caret && !shift ? Math.max(anchor, caret)
                    : caret < text.length() ? text.offsetByCodePoints(caret, 1) : caret, shift);
        } else if (key == Keys.HOME) {
            moveCaret(0, shift);
        } else if (key == Keys.END) {
            moveCaret(text.length(), shift);
        } else if (key == Keys.ENTER || key == Keys.KP_ENTER) {
            onEnter.run();
        } else {
            return false;
        }
        return true;
    }

    /** Characters outside the Basic Multilingual Plane arrive as two halves; they go in together or not at all. */
    @Override
    public boolean charTyped(char character) {
        if (!focused || character < ' ' || character == 127) {
            return false;
        }
        if (Character.isHighSurrogate(character)) {
            pendingHighSurrogate = character;
            return true;
        }
        String typed = String.valueOf(character);
        if (Character.isLowSurrogate(character)) {
            if (pendingHighSurrogate == 0) {
                return true;
            }
            typed = new String(new char[]{pendingHighSurrogate, character});
        }
        pendingHighSurrogate = 0;
        replaceSelection(typed);
        return true;
    }

    private void moveCaret(int position, boolean extend) {
        caret = position;
        if (!extend) {
            anchor = caret;
        }
    }

    private void copySelection() {
        if (anchor != caret) {
            input.setClipboard(text.substring(Math.min(anchor, caret), Math.max(anchor, caret)));
        }
    }

    /** Puts {@code inserted} in place of the selection (or at the caret), cut to what fits in the length limit. */
    private void replaceSelection(String inserted) {
        int start = Math.min(anchor, caret);
        int end = Math.max(anchor, caret);
        int room = maxLength - (text.length() - (end - start));
        if (inserted.length() > room) {
            int cut = Math.max(0, room);
            if (cut > 0 && Character.isHighSurrogate(inserted.charAt(cut - 1))) {
                cut--;
            }
            inserted = inserted.substring(0, cut);
        }
        if (start == end && inserted.isEmpty()) {
            return;
        }
        text = text.substring(0, start) + inserted + text.substring(end);
        caret = anchor = start + inserted.length();
        GuiSounds.play(GuiSounds.Sound.TYPING);
        onChange.accept(text);
    }

    /** The text with control characters (line breaks, tabs) removed, as pasted into a single line. */
    static String printable(String text) {
        StringBuilder result = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= ' ' && c != 127) {
                result.append(c);
            }
        }
        return result.toString();
    }

    private boolean shiftDown() {
        return input.isKeyDown(Keys.LEFT_SHIFT) || input.isKeyDown(Keys.RIGHT_SHIFT);
    }

    /** Ctrl or Cmd, but not AltGr, which Windows reports as Ctrl with Alt and which types characters. */
    private boolean commandDown() {
        boolean alt = input.isKeyDown(Keys.LEFT_ALT) || input.isKeyDown(Keys.RIGHT_ALT);
        return !alt && (input.isKeyDown(Keys.LEFT_CONTROL) || input.isKeyDown(Keys.RIGHT_CONTROL)
                || input.isKeyDown(LEFT_SUPER) || input.isKeyDown(RIGHT_SUPER));
    }
}
