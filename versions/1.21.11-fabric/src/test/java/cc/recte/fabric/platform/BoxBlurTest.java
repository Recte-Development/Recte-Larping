package cc.recte.fabric.platform;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BoxBlurTest {
    @ParameterizedTest
    @CsvSource({
            // Deviations whose squares are r(r + 1) give r exactly.
            "1.41421356, 1",
            "2.44948974, 2",
            "3.46410162, 3",
            "20.4939015, 20",
            // A 4 and a 10 GUI pixel blur at GUI scale 2: deviations of 8 / 3 and 20 / 3 texels.
            "2.6666667, 2",
            "6.6666667, 6",
    })
    void picksTheRadiusWhosePassesSpreadLikeTheGaussian(float sigma, int radius) {
        assertEquals(radius, BoxBlur.radius(sigma));
    }

    @ParameterizedTest
    @CsvSource({"0", "0.1", "0.6"})
    void neverGoesBelowOneTexel(float sigma) {
        // The shader falls back to the menu blur option for a radius under one half.
        assertEquals(1, BoxBlur.radius(sigma));
    }
}
