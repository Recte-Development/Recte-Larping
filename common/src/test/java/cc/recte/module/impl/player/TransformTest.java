package cc.recte.module.impl.player;

import org.junit.jupiter.api.Test;

import java.nio.FloatBuffer;

import static cc.recte.module.impl.player.Points.apply;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class TransformTest {
    @Test
    void rotatesCounterclockwiseLookingDownEachAxis() {
        assertArrayEquals(new float[] {0, 0, 1}, apply(new Transform().rotateX(90), 0, 1, 0), 1e-6f);
        assertArrayEquals(new float[] {1, 0, 0}, apply(new Transform().rotateY(90), 0, 0, 1), 1e-6f);
        assertArrayEquals(new float[] {0, 1, 0}, apply(new Transform().rotateZ(90), 1, 0, 0), 1e-6f);
    }

    @Test
    void appliesLaterCallsFirstToThePoint() {
        assertArrayEquals(new float[] {2, 0, 0}, apply(new Transform().translate(1, 0, 0).rotateY(90), 0, 0, 1),
                1e-6f);
        assertArrayEquals(new float[] {2, 0, 0}, apply(new Transform().scale(2, 2, 2).translate(1, 0, 0), 0, 0, 0),
                1e-6f);
    }

    @Test
    void identityDropsEverythingBefore() {
        Transform transform = new Transform().translate(3, 4, 5).rotateZ(30).scale(2, 2, 2).identity();

        assertArrayEquals(new float[] {1, 2, 3}, apply(transform, 1, 2, 3), 0f);
    }

    @Test
    void buffersColumnMajorFromPositionZero() {
        FloatBuffer buffer = new Transform().translate(7, 8, 9).buffer();

        assertEquals(0, buffer.position());
        assertEquals(16, buffer.remaining());
        assertEquals(7, buffer.get(12), 0f);
        assertEquals(8, buffer.get(13), 0f);
        assertEquals(9, buffer.get(14), 0f);
        assertEquals(1, buffer.get(15), 0f);
    }
}
