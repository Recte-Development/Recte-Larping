package cc.recte.gui.widget;

import cc.recte.platform.FontRole;
import cc.recte.platform.Fonts;
import cc.recte.platform.Input;
import cc.recte.platform.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextFieldTest {
    private final Set<Integer> held = new HashSet<Integer>();
    private final List<String> changes = new ArrayList<String>();
    private String clipboard = "";
    private final Input input = new Input() {
        @Override
        public boolean isKeyDown(int key) {
            return held.contains(key);
        }

        @Override
        public String clipboard() {
            return clipboard;
        }

        @Override
        public void setClipboard(String text) {
            clipboard = text;
        }
    };
    /** Every character is 5 wide, so pointer positions map to characters predictably. */
    private final Fonts fonts = new Fonts() {
        @Override
        public float width(FontRole font, String text) {
            return text.codePointCount(0, text.length()) * 5f;
        }

        @Override
        public float lineHeight(FontRole font) {
            return 10f;
        }
    };
    private TextField field;

    @BeforeEach
    void focusAnEmptyField() {
        field = new TextField(input, fonts, "", false, 10);
        field.setOnChange(changes::add);
        field.setBounds(0, 0, 200, 20);
        field.focus();
    }

    private void type(String text) {
        for (char c : text.toCharArray()) {
            field.charTyped(c);
        }
    }

    private void press(int key, int... modifiers) {
        for (int modifier : modifiers) {
            held.add(modifier);
        }
        field.keyPressed(key);
        held.clear();
    }

    @Test
    void typesAndDeletesAroundTheCaret() {
        type("abcd");
        press(Keys.LEFT);
        press(Keys.BACKSPACE);
        press(Keys.HOME);
        press(Keys.DELETE);
        type("X");

        assertEquals("Xbd", field.text());
        assertEquals("Xbd", changes.get(changes.size() - 1));
    }

    @Test
    void shiftArrowsSelectAndTypingReplacesTheSelection() {
        type("hello");
        press(Keys.LEFT, Keys.LEFT_SHIFT);
        press(Keys.LEFT, Keys.RIGHT_SHIFT);
        type("p!");

        assertEquals("help!", field.text());
    }

    @Test
    void copiesCutsAndPastesThroughTheClipboard() {
        type("abc");
        press(Keys.A, Keys.LEFT_CONTROL);
        press(Keys.C, Keys.LEFT_CONTROL);
        assertEquals("abc", clipboard);

        press(Keys.X, Keys.RIGHT_CONTROL);
        assertEquals("", field.text());

        press(Keys.V, Keys.LEFT_CONTROL);
        press(Keys.V, Keys.LEFT_CONTROL);
        assertEquals("abcabc", field.text());
    }

    @Test
    void pastedLineBreaksAndTabsAreDropped() {
        clipboard = "a\nb\tc\r";
        press(Keys.V, Keys.LEFT_CONTROL);

        assertEquals("abc", field.text());
    }

    @Test
    void stopsAtTheLengthLimit() {
        type("0123456789");
        type("ab");
        clipboard = "xyz";
        press(Keys.V, Keys.LEFT_CONTROL);

        assertEquals("0123456789", field.text());
    }

    @Test
    void movesOverSurrogatePairsWhole() {
        type("a\uD83D\uDE00b");
        press(Keys.LEFT);
        press(Keys.LEFT);
        press(Keys.BACKSPACE);

        assertEquals("\uD83D\uDE00b", field.text());
        press(Keys.END);
        press(Keys.LEFT);
        press(Keys.BACKSPACE);
        assertEquals("b", field.text());
    }

    @Test
    void clickingPlacesTheCaretAtTheNearestCharacterBoundary() {
        type("abcdef");
        field.mouseClicked(6f + 12f, 5f, 0);
        field.mouseReleased(18f, 5f, 0);
        type("_");

        assertEquals("ab_cdef", field.text());
    }

    @Test
    void altGrCombinationsAreNotShortcuts() {
        type("abc");
        press(Keys.A, Keys.LEFT_CONTROL, Keys.RIGHT_ALT);
        type("@");

        assertEquals("abc@", field.text());
    }

    @Test
    void aCharacterThatNeedsTwoCharsDoesNotGoInHalfway() {
        type("012345678");
        type("\uD83D\uDE00");
        assertEquals("012345678", field.text());

        press(Keys.BACKSPACE);
        type("\uD83D\uDE00");
        assertEquals("01234567\uD83D\uDE00", field.text());
    }

    @Test
    void ignoresKeysAndCharactersWhileUnfocused() {
        field.blur();

        assertFalse(field.charTyped('a'));
        assertFalse(field.keyPressed(Keys.BACKSPACE));
        assertTrue(field.text().isEmpty());
        assertTrue(changes.isEmpty());
    }
}
