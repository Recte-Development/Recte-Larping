package cc.recte.gui.loading;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LoadingScreenTest {
    private static final long MILLIS = 1_000_000L;

    @ParameterizedTest(name = "{0} ms: {1} characters")
    @CsvSource({
            "0, 0",
            "749, 0",
            "750, 0",
            "825, 1",
            "1049, 3",
            "1050, 4",
            "1125, 5",
            "60000, 5",
    })
    void typesOneCharacterEvery75MillisecondsFrom750(long elapsed, int characters) {
        assertEquals(characters, LoadingScreen.charactersShown(elapsed));
    }

    @Test
    void holdsTheNameUntilItIsTypedOutEvenWhenLoadingFinishesFirst() {
        LoadingScreen.Clock clock = new LoadingScreen.Clock();
        for (long millis = 0; millis < 1550; millis += 10) {
            assertEquals(0.0, clock.frame(millis * MILLIS, millis >= 100).fade(0, 400), 0.0);
        }
        assertEquals(1550, LoadingScreen.minimumMillis());
        assertEquals(0L, clock.frame(1550 * MILLIS, true).fadingMillis);
        LoadingScreen.Timing timing = null;
        for (long millis = 1560; millis <= 1750; millis += 10) {
            timing = clock.frame(millis * MILLIS, true);
        }
        assertEquals(0.5, timing.fade(0, 400), 1e-9);
    }

    @Test
    void startsFadingWhenLoadingFinishesAfterTheMinimum() {
        LoadingScreen.Clock clock = new LoadingScreen.Clock();
        for (long millis = 0; millis < 3000; millis += 10) {
            clock.frame(millis * MILLIS, false);
        }
        LoadingScreen.Timing timing = null;
        for (long millis = 3000; millis <= 3400; millis += 10) {
            timing = clock.frame(millis * MILLIS, true);
        }

        assertEquals(1.0, timing.fade(0, 400), 1e-9);
        assertEquals(0.0, timing.fade(400, 500), 1e-9);
    }

    @Test
    void aStalledFrameAdvancesTheIntroByOnly50Milliseconds() {
        LoadingScreen.Clock clock = new LoadingScreen.Clock();
        clock.frame(0, false);
        clock.frame(10 * MILLIS, false);
        LoadingScreen.Timing afterStall = clock.frame(2010 * MILLIS, false);

        assertEquals(60L, afterStall.elapsedMillis);
    }
}
