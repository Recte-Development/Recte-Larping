package cc.recte.module.impl.cosmetic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class AffineTest {
    private static final float QUARTER_TURN = (float) (Math.PI / 2);

    @Test
    void rotationsFollowTheRightHandRule() {
        assertArrayEquals(new float[] {0, 0, -1}, apply(new Affine().rotateY(QUARTER_TURN), 1, 0, 0), 1e-6f);
        assertArrayEquals(new float[] {0, 1, 0}, apply(new Affine().rotateZ(QUARTER_TURN), 1, 0, 0), 1e-6f);
        assertArrayEquals(new float[] {0, 0, 1}, apply(new Affine().rotateX(QUARTER_TURN), 0, 1, 0), 1e-6f);
    }

    @Test
    void laterOperationsApplyToThePointFirst() {
        Affine transform = new Affine().translate(1, 2, 3).scale(2).rotateZ(QUARTER_TURN);

        assertArrayEquals(new float[] {1, 4, 3}, apply(transform, 1, 0, 0), 1e-6f);
    }

    @Test
    void unitZIsTheTransformedDepthAxis() {
        float[] axis = new float[3];
        new Affine().scale(3).rotateY(QUARTER_TURN).unitZ(axis);

        assertArrayEquals(new float[] {1, 0, 0}, axis, 1e-6f);
    }

    private static float[] apply(Affine transform, float x, float y, float z) {
        float[] out = new float[3];
        transform.transform(x, y, z, out, 0);
        return out;
    }
}
