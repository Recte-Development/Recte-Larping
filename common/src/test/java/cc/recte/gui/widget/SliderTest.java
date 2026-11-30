package cc.recte.gui.widget;

import cc.recte.platform.FontRole;
import cc.recte.platform.Fonts;
import cc.recte.platform.Input;
import cc.recte.setting.NumberSetting;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
        assertEquals(2.5, Slider.parse(" 2.5 "), 0.0);
        assertEquals(2.5, Slider.parse("2,5"), 0.0);
        assertEquals(-3.0, Slider.parse("-3"), 0.0);
    }

    @Test
    void rejectsTextThatIsNotAFiniteNumber() {
        assertNull(Slider.parse(""));
        assertNull(Slider.parse("abc"));
        assertNull(Slider.parse("NaN"));
        assertNull(Slider.parse("Infinity"));
    }
}
