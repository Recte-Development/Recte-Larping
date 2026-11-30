package cc.recte.module.impl;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static cc.recte.module.impl.SettingValues.set;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TimeChangerTest {
    private final TimeChanger changer = new TimeChanger();

    @ParameterizedTest
    @CsvSource({
            "6000, 0, 6000",
            "6000, 23999, 6000",
            "6000, 30000, 30000",
            "18000, 50000, 66000",
            "0, 47999, 24000",
            // 24000 is the next sunrise, which is time 0 of the same day.
            "24000, 30000, 24000",
            "6000, -1, -18000",
    })
    void keepsTheDayAndReplacesTheTimeWithinIt(int time, long worldDayTime, long shown) {
        set(changer, "Time", time);

        assertEquals(shown, changer.dayTime(worldDayTime));
    }

    @Test
    void commandWithoutTicksTogglesTheModule() {
        assertEquals("TimeChanger enabled.", changer.toggleByCommand());
        assertTrue(changer.isEnabled());
        assertEquals("TimeChanger disabled.", changer.toggleByCommand());
        assertFalse(changer.isEnabled());
    }

    @ParameterizedTest
    @CsvSource({"0, true", "500, true", "13500, true", "24000, true", "250, false", "-500, false", "24500, false"})
    void commandTakesTimesInStepsOf500UpToADay(int ticks, boolean accepted) {
        assertEquals(accepted, TimeChanger.isCommandTime(ticks));
    }

    @Test
    void commandWithTicksSetsTheTimeWithoutEnabling() {
        assertEquals("TimeChanger time set to 18000.", changer.setTimeByCommand(18000));

        assertFalse(changer.isEnabled());
        assertEquals(18000, changer.dayTime(0));
    }
}
