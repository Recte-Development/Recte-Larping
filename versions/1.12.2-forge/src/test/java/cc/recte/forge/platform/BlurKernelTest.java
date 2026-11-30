package cc.recte.forge.platform;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlurKernelTest {
    private static final float EPSILON = 1e-5f;

    @ParameterizedTest
    @ValueSource(floats = {0.4f, 1, 2.5f, 6, 40})
    void weightsAddUpToOneAcrossBothSides(float sigma) {
        BlurKernel kernel = new BlurKernel();
        kernel.set(sigma);

        float total = kernel.weights[0];
        for (int tap = 1; tap < kernel.taps; tap++) {
            total += 2 * kernel.weights[tap];
        }
        assertEquals(1, total, EPSILON);
    }

    @Test
    void eachTapSitsBetweenTheTwoTexelsItMerges() {
        BlurKernel kernel = new BlurKernel();
        kernel.set(3);

        // Three deviations of 3 reach 9 texels: the center plus five taps for texels 1-2, 3-4, 5-6, 7-8 and 9.
        assertEquals(6, kernel.taps);
        for (int tap = 1; tap < kernel.taps - 1; tap++) {
            assertTrue(kernel.offsets[tap] > 2 * tap - 1 && kernel.offsets[tap] < 2 * tap,
                    "tap " + tap + " at " + kernel.offsets[tap]);
        }
        assertEquals(9, kernel.offsets[kernel.taps - 1], EPSILON);
    }

    @Test
    void aZeroDeviationKeepsTheImage() {
        BlurKernel kernel = new BlurKernel();
        kernel.set(0);

        assertEquals(1, kernel.taps);
        assertEquals(1, kernel.weights[0], EPSILON);
    }

    @Test
    void wideDeviationsStopAtTheTapLimit() {
        BlurKernel kernel = new BlurKernel();
        kernel.set(100);

        assertEquals(BlurKernel.MAX_TAPS, kernel.taps);
        assertTrue(kernel.offsets[BlurKernel.MAX_TAPS - 1] <= 2 * (BlurKernel.MAX_TAPS - 1));
    }
}
