package cc.recte.gui.widget;

import cc.recte.platform.Keys;
import cc.recte.setting.KeySetting;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KeybindButtonTest {
    @Test
    void namesKeysForPeople() {
        assertEquals("Right Shift", KeybindButton.keyName(Keys.RIGHT_SHIFT));
        assertEquals("Keypad Enter", KeybindButton.keyName(Keys.KP_ENTER));
        assertEquals("F11", KeybindButton.keyName(Keys.byName("F11")));
        assertEquals("V", KeybindButton.keyName(Keys.V));
        assertEquals("Unbound", KeybindButton.keyName(Keys.NONE));
    }

    private static KeybindButton listening(KeySetting setting) {
        KeybindButton button = new KeybindButton(setting);
        button.setBounds(0, 0, 220, 26);
        assertTrue(button.mouseClicked(130, 10, 0));
        assertTrue(button.capturesKeyboard());
        return button;
    }

    @Test
    void bindsTheNextKeyPressed() {
        KeySetting setting = new KeySetting("Keybind", "", Keys.NONE);
        KeybindButton button = listening(setting);

        assertTrue(button.keyPressed(Keys.V));

        assertEquals(Keys.V, setting.key());
        assertFalse(button.capturesKeyboard());
    }

    @ParameterizedTest
    @ValueSource(ints = {Keys.ESCAPE, Keys.BACKSPACE, Keys.DELETE})
    void escapeBackspaceAndDeleteUnbind(int key) {
        KeySetting setting = new KeySetting("Keybind", "", Keys.RIGHT_SHIFT);
        KeybindButton button = listening(setting);

        button.keyPressed(key);

        assertEquals(Keys.NONE, setting.key());
    }

    @Test
    void theClearButtonUnbindsEvenWhileListening() {
        KeySetting setting = new KeySetting("Keybind", "", Keys.V);
        KeybindButton button = listening(setting);

        assertTrue(button.mouseClicked(205, 10, 0));

        assertEquals(Keys.NONE, setting.key());
        assertFalse(button.capturesKeyboard());
    }

    @Test
    void theClearButtonUnbinds() {
        KeySetting setting = new KeySetting("Keybind", "", Keys.V);
        KeybindButton button = new KeybindButton(setting);
        button.setBounds(0, 0, 220, 26);

        assertTrue(button.mouseClicked(205, 10, 0));

        assertEquals(Keys.NONE, setting.key());
    }
}
