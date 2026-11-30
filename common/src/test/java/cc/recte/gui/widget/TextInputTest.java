package cc.recte.gui.widget;

import cc.recte.platform.FontRole;
import cc.recte.platform.Fonts;
import cc.recte.platform.Input;
import cc.recte.platform.Keys;
import cc.recte.setting.TextSetting;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextInputTest {
    private static final Input NO_INPUT = new Input() {
        @Override
        public boolean isKeyDown(int key) {
            return false;
        }

        @Override
        public String clipboard() {
            return "";
        }

        @Override
        public void setClipboard(String text) {
        }
    };
    private static final Fonts FIXED_WIDTH = new Fonts() {
        @Override
        public float width(FontRole font, String text) {
            return text.length() * 5f;
        }

        @Override
        public float lineHeight(FontRole font) {
            return 10f;
        }
    };

    private static TextInput editing(TextSetting setting) {
        TextInput input = new TextInput(setting, NO_INPUT, FIXED_WIDTH);
        input.setBounds(0, 0, 220, 26);
        assertTrue(input.mouseClicked(215, 13, 0));
        assertTrue(input.capturesKeyboard());
        return input;
    }

    private static void type(TextInput input, String text) {
        for (char character : text.toCharArray()) {
            assertTrue(input.charTyped(character));
        }
    }

    @Test
    void enterKeepsTheTypedText() {
        TextSetting setting = new TextSetting("Label", "", "ab", 16);
        TextInput input = editing(setting);
        type(input, "cd");
        assertEquals("ab", setting.get());

        assertTrue(input.keyPressed(Keys.ENTER));

        assertEquals("abcd", setting.get());
        assertFalse(input.capturesKeyboard());
    }

    @Test
    void escapeRestoresTheOldText() {
        TextSetting setting = new TextSetting("Label", "", "ab", 16);
        TextInput input = editing(setting);
        type(input, "cd");

        assertTrue(input.keyPressed(Keys.ESCAPE));
        assertEquals("ab", setting.get());
        assertFalse(input.capturesKeyboard());

        assertTrue(input.mouseClicked(215, 13, 0));
        input.blur();
        assertEquals("ab", setting.get());
    }

    @Test
    void aClickElsewhereKeepsTheTypedText() {
        TextSetting setting = new TextSetting("Label", "", "", 16);
        TextInput input = editing(setting);
        type(input, "x");

        input.blur();

        assertEquals("x", setting.get());
        assertFalse(input.capturesKeyboard());
    }

    @Test
    void typingStopsAtTheMaximumLength() {
        TextSetting setting = new TextSetting("Label", "", "", 4);
        TextInput input = editing(setting);
        type(input, "abcdef");
        input.keyPressed(Keys.KP_ENTER);
        assertEquals("abcd", setting.get());
    }

    @Test
    void ignoresKeysAndRightClicksWhileClosed() {
        TextSetting setting = new TextSetting("Label", "", "ab", 16);
        TextInput input = new TextInput(setting, NO_INPUT, FIXED_WIDTH);
        input.setBounds(0, 0, 220, 26);

        assertFalse(input.mouseClicked(215, 13, 1));
        assertFalse(input.keyPressed(Keys.BACKSPACE));
        assertFalse(input.charTyped('x'));
        assertEquals("ab", setting.get());
    }
}
