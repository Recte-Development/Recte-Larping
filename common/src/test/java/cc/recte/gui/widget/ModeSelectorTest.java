package cc.recte.gui.widget;

import cc.recte.setting.ModeSetting;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModeSelectorTest {
    /** Opens the dropdown of a row at the top of a tall list; its first item starts 26 units down. */
    private static ModeSelector opened(ModeSetting setting) {
        ModeSelector selector = new ModeSelector(setting);
        selector.setBounds(0, 0, 220, 26);
        selector.setViewport(0, 500);
        assertTrue(selector.mouseClicked(115, 10, 0));
        assertTrue(selector.hasPopup());
        return selector;
    }

    @Test
    void optionsWithoutIconsKeepTheirTwentyUnitRows() {
        ModeSetting style = new ModeSetting("Style", "", "Flat", "Flat", "Round", "Sharp");
        ModeSelector selector = opened(style);
        assertEquals(20f, selector.itemHeight(), 0f);

        selector.mouseClicked(120, 26 + 45, 0);

        assertEquals("Sharp", style.get());
    }

    @Test
    void anOptionWithAnIconMakesEveryRowTallEnoughForIt() {
        ModeSetting slot = new ModeSetting("Slot", "", "None", "None", "Wave", "Dance")
                .iconOption("Wave", "textures/gui/emotes/wave.png");
        ModeSelector selector = opened(slot);
        assertEquals(30f, selector.itemHeight(), 0f);

        selector.mouseClicked(120, 26 + 45, 0);

        assertEquals("Wave", slot.get());
    }
}
