package cc.recte.gui.widget;

import cc.recte.setting.ActionSetting;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ActionButtonTest {
    @Test
    void aLeftClickInTheRowRunsTheActionOnce() {
        AtomicInteger runs = new AtomicInteger();
        ActionButton button = new ActionButton(new ActionSetting("Refresh images", "", runs::incrementAndGet));
        button.setBounds(10, 40, 200, 26);

        assertFalse(button.mouseClicked(100, 52, 1));
        assertFalse(button.mouseClicked(100, 10, 0));
        assertEquals(0, runs.get());

        assertTrue(button.mouseClicked(15, 45, 0));
        assertEquals(1, runs.get());
    }

    @Test
    void followsTheRowWhenItMoves() {
        AtomicInteger runs = new AtomicInteger();
        ActionButton button = new ActionButton(new ActionSetting("Refresh images", "", runs::incrementAndGet));
        button.setBounds(10, 40, 200, 26);
        button.setBounds(10, 140, 200, 26);

        assertFalse(button.mouseClicked(100, 52, 0));
        assertTrue(button.mouseClicked(100, 152, 0));
        assertEquals(1, runs.get());
    }
}
