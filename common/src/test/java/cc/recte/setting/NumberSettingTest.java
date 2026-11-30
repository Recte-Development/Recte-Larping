package cc.recte.setting;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NumberSettingTest {
    @ParameterizedTest(name = "[{0}, {1}] step {2}: {3} -> {4}")
    @CsvSource({
            "0, 10, 1, 15, 10",
            "0, 10, 1, -5, 0",
            "0, 10, 1, 3.4, 3",
            "0, 10, 1, 3.5, 4",
            "1, 9, 2, 4, 5",
            "1, 9, 2, 3.9, 3",
            "-10, -2, 0.5, -3.3, -3.5",
            "-10, -2, 0.5, -1, -2",
            "-10, -2, 0.5, -20, -10",
            "-1, 1, 0.25, -0.6, -0.5",
            "-1, 1, 0.25, 0.13, 0.25",
            "0, 1, 0.1, 0.3, 0.3",
            "0, 1, 0.1, 0.7, 0.7",
            "0.05, 0.95, 0.1, 0.16, 0.15",
            "-1, 0, 0.1, -0.3, -0.3",
    })
    void clampsAndSnapsToStepsCountedFromMin(double min, double max, double step, double input, double expected) {
        NumberSetting setting = new NumberSetting("Size", "", min, min, max, step);
        setting.set(input);
        assertEquals(expected, setting.get(), 0.0);
    }

    @Test
    void storesEveryHundredthAcrossZeroExactly() {
        NumberSetting setting = new NumberSetting("Offset", "", 0, -1, 1, 0.01);
        for (int hundredths = -100; hundredths <= 100; hundredths++) {
            setting.set(hundredths / 100.0 + 0.001);
            assertEquals(hundredths / 100.0, setting.get(), 0.0);
        }
    }
}
