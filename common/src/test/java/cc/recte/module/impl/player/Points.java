package cc.recte.module.impl.player;

/** Where transforms put points, for assertions. */
public final class Points {
    private Points() {
    }

    public static float[] apply(Transform transform, float x, float y, float z) {
        float[] point = new float[3];
        for (int row = 0; row < 3; row++) {
            point[row] = transform.get(row, 0) * x + transform.get(row, 1) * y + transform.get(row, 2) * z
                    + transform.get(row, 3);
        }
        return point;
    }

    /** The point mirrored across the x = 0 plane, which swaps the left and right hand. */
    public static float[] mirror(float[] point) {
        return new float[] {-point[0], point[1], point[2]};
    }
}
