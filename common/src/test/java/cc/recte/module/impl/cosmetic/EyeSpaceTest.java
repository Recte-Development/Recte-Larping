package cc.recte.module.impl.cosmetic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class EyeSpaceTest {
    @Test
    void findsThePerspectiveCameraInATranslatedRotatedScaledFrame() {
        // Model-view = translate(1, 2, -5) * rotateY(90 degrees) * scale(2), column-major.
        float[] modelView = {
                0, 0, -2, 0,
                0, 2, 0, 0,
                2, 0, 0, 0,
                1, 2, -5, 1};

        // The eye at the origin is, in the model's frame, inverse(scale) * inverse(rotation) * (-1, -2, 5).
        assertArrayEquals(new float[] {-2.5f, -1, -0.5f}, EyeSpace.viewerIn(modelView, false), 1e-5f);
    }

    @Test
    void anOrthographicViewerIsFarAlongTheViewAxis() {
        float[] identity = {1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1};

        assertArrayEquals(new float[] {0, 0, 10000}, EyeSpace.viewerIn(identity, true), 1e-3f);
    }
}
