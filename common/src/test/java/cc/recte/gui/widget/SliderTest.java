package cc.recte.gui.widget;

import cc.recte.platform.FontRole;
import cc.recte.platform.Fonts;
import cc.recte.platform.Input;
import cc.recte.setting.NumberSetting;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SliderTest {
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

    @Test
    void closingTheValueBoxWithoutTypingKeepsAValueItShowsRounded() {
        NumberSetting setting = new NumberSetting("Size", "", 0.25, 0.05, 1, 0.1);
        Slider slider = new Slider(setting, NO_INPUT, FIXED_WIDTH);
        slider.setBounds(0, 0, 220, 26);

        assertTrue(slider.mouseClicked(200, 10, 0));
        assertTrue(slider.capturesKeyboard());
        slider.blur();

        assertEquals(0.25, setting.get(), 1e-9);
    }

    @ParameterizedTest(name = "[{0}, {1}] step {2} at {3} -> {4}")
    @CsvSource({
            "0, 10, 1, 0, 0",
            "0, 10, 1, 1, 10",
            "0, 10, 1, 0.5, 5",
            "0, 10, 1, 0.33, 3",
            "0, 10, 1, -0.4, 0",
            "0, 10, 1, 1.7, 10",
            "-1, 1, 0.25, 0.6, 0.25",
            "0.5, 2, 0.05, 0.3, 0.95",
    })
    void trackPositionsMapToSnappedValues(double min, double max, double step, double fraction, double expected) {
        NumberSetting setting = new NumberSetting("Size", "", min, min, max, step);
        setting.set(Slider.valueAt(setting, fraction));
        assertEquals(expected, setting.get(), 1e-9);
    }

    @Test
    void valuesMapBackToTrackPositions() {
        NumberSetting setting = new NumberSetting("Size", "", 25, 0, 100, 5);
        assertEquals(0.25, Slider.fractionOf(setting), 1e-9);
        setting.set(100.0);
        assertEquals(1.0, Slider.fractionOf(setting), 1e-9);
    }

    @ParameterizedTest(name = "{0} with step {1} reads {2}")
    @CsvSource({
            "5, 1, 5",
            "0.3, 0.1, 0.3",
            "0.85, 0.05, 0.85",
            "1.5, 0.5, 1.5",
            "0.125, 0.125, 0.125",
            "0.0001, 0.0001, 0.000",
            "-2.5, 0.5, -2.5",
    })
    void showsAsManyDecimalsAsTheStepHasUpToThree(double value, double step, String expected) {
        assertEquals(expected, Slider.format(value, step));
    }

    @Test
    void readsTypedValuesWithAPointOrAComma() {
        NumberSetting plain = new NumberSetting("Size", "", 0, -10, 10, 0.5);
        assertEquals(2.5, Slider.parse(plain, " 2.5 "), 0.0);
        assertEquals(2.5, Slider.parse(plain, "2,5"), 0.0);
        assertEquals(-3.0, Slider.parse(plain, "-3"), 0.0);
    }

    @Test
    void rejectsTextThatIsNotAFiniteNumber() {
        NumberSetting plain = new NumberSetting("Size", "", 0, -10, 10, 0.5);
        assertNull(Slider.parse(plain, ""));
        assertNull(Slider.parse(plain, "abc"));
        assertNull(Slider.parse(plain, "NaN"));
        assertNull(Slider.parse(plain, "Infinity"));
    }

    @Test
    void percentSettingsShowAndTakeHundredths() {
        NumberSetting opacity = new NumberSetting("Opacity", "", 0.25, 0, 1, 0.05).displayAsPercent();
        assertEquals("25%", Slider.display(opacity, opacity.get()));
        assertEquals("25", Slider.editable(opacity));
        assertEquals(0.3, Slider.parse(opacity, "30"), 1e-9);
        assertEquals(0.3, Slider.parse(opacity, "30 %"), 1e-9);
    }

    @Test
    void settingsWithAUnitShowItAndAcceptItWhenTyped() {
        NumberSetting duration = new NumberSetting("Duration", "", 2.5, 0, 10, 0.5).suffix(" blocks");
        assertEquals("2.5 blocks", Slider.display(duration, duration.get()));
        assertEquals("2.5", Slider.editable(duration));
        assertEquals(3.0, Slider.parse(duration, "3 blocks"), 0.0);
        assertEquals(3.0, Slider.parse(duration, "3"), 0.0);
    }

    @Test
    void aSettingWithAUnitPutsItsTrackOnASecondLine() {
        NumberSetting duration = new NumberSetting("Duration", "", 2.5, 0, 10, 0.5).suffix("s");
        Slider slider = new Slider(duration, NO_INPUT, FIXED_WIDTH);
        assertEquals(38f, slider.rowHeight(), 0f);
        slider.setBounds(0, 0, 220, 38);

        assertFalse(slider.mouseClicked(20, 10, 0));
        assertTrue(slider.mouseClicked(20, 31, 0));
        slider.mouseReleased(20, 31, 0);
        assertTrue(slider.mouseClicked(200, 10, 0));
        assertTrue(slider.capturesKeyboard());
    }
}
