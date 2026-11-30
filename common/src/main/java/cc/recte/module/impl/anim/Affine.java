package cc.recte.module.impl.anim;

/**
 * A rotation, scale and translation built up like a pose stack, for prop maths done in common code; also holds the
 * quaternion helpers props use. Quaternions are float[4] (x, y, z, w).
 */
public final class Affine implements PropPose {
    /** Row-major 3x4: the linear part in columns 0-2, the translation in column 3. */
    private final float[] m = {1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0};

    public Affine copy() {
        Affine copy = new Affine();
        System.arraycopy(m, 0, copy.m, 0, m.length);
        return copy;
    }

    @Override
    public void translate(float x, float y, float z) {
        for (int row = 0; row < 3; row++) {
            m[row * 4 + 3] += m[row * 4] * x + m[row * 4 + 1] * y + m[row * 4 + 2] * z;
        }
    }

    @Override
    public void rotate(float x, float y, float z, float w) {
        float[] r = {
                1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w),
                2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w),
                2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)};
        for (int row = 0; row < 3; row++) {
            float a = m[row * 4];
            float b = m[row * 4 + 1];
            float c = m[row * 4 + 2];
            for (int column = 0; column < 3; column++) {
                m[row * 4 + column] = a * r[column] + b * r[3 + column] + c * r[6 + column];
            }
        }
    }

    @Override
    public void scale(float x, float y, float z) {
        for (int row = 0; row < 3; row++) {
            m[row * 4] *= x;
            m[row * 4 + 1] *= y;
            m[row * 4 + 2] *= z;
        }
    }

    /** Where a point lands. */
    public float[] point(float x, float y, float z) {
        float[] out = new float[3];
        for (int row = 0; row < 3; row++) {
            out[row] = m[row * 4] * x + m[row * 4 + 1] * y + m[row * 4 + 2] * z + m[row * 4 + 3];
        }
        return out;
    }

    /** Where a direction points, without the translation; not normalized. */
    public float[] direction(float x, float y, float z) {
        float[] out = new float[3];
        for (int row = 0; row < 3; row++) {
            out[row] = m[row * 4] * x + m[row * 4 + 1] * y + m[row * 4 + 2] * z;
        }
        return out;
    }

    public static float[] axisX(float angle) {
        return new float[]{(float) Math.sin(angle / 2), 0, 0, (float) Math.cos(angle / 2)};
    }

    public static float[] axisY(float angle) {
        return new float[]{0, (float) Math.sin(angle / 2), 0, (float) Math.cos(angle / 2)};
    }

    public static float[] axisZ(float angle) {
        return new float[]{0, 0, (float) Math.sin(angle / 2), (float) Math.cos(angle / 2)};
    }

    /** Hamilton product: rotating by the result is rotating by b, then by a. */
    public static float[] multiply(float[] a, float[] b) {
        return new float[]{
                a[3] * b[0] + a[0] * b[3] + a[1] * b[2] - a[2] * b[1],
                a[3] * b[1] - a[0] * b[2] + a[1] * b[3] + a[2] * b[0],
                a[3] * b[2] + a[0] * b[1] - a[1] * b[0] + a[2] * b[3],
                a[3] * b[3] - a[0] * b[0] - a[1] * b[1] - a[2] * b[2]};
    }

    /** JOML's rotationZYX(roll, yaw, pitch): x first, then y, then z. */
    public static float[] zyx(float roll, float yaw, float pitch) {
        return multiply(multiply(axisZ(roll), axisY(yaw)), axisX(pitch));
    }

    /** JOML's rotationXYZ(x, y, z): z first, then y, then x. */
    public static float[] xyz(float x, float y, float z) {
        return multiply(multiply(axisX(x), axisY(y)), axisZ(z));
    }

    /** Rotates a vector by a unit quaternion. */
    public static float[] rotate(float[] q, float x, float y, float z) {
        Affine affine = new Affine();
        affine.rotate(q[0], q[1], q[2], q[3]);
        return affine.direction(x, y, z);
    }

    /** The unit quaternion of an orthonormal rotation matrix given by rows. */
    public static float[] fromMatrix(float r00, float r01, float r02, float r10, float r11, float r12, float r20,
                                     float r21, float r22) {
        float trace = r00 + r11 + r22;
        if (trace > 0) {
            float s = (float) Math.sqrt(trace + 1) * 2;
            return new float[]{(r21 - r12) / s, (r02 - r20) / s, (r10 - r01) / s, 0.25f * s};
        }
        if (r00 > r11 && r00 > r22) {
            float s = (float) Math.sqrt(1 + r00 - r11 - r22) * 2;
            return new float[]{0.25f * s, (r01 + r10) / s, (r02 + r20) / s, (r21 - r12) / s};
        }
        if (r11 > r22) {
            float s = (float) Math.sqrt(1 + r11 - r00 - r22) * 2;
            return new float[]{(r01 + r10) / s, 0.25f * s, (r12 + r21) / s, (r02 - r20) / s};
        }
        float s = (float) Math.sqrt(1 + r22 - r00 - r11) * 2;
        return new float[]{(r02 + r20) / s, (r12 + r21) / s, 0.25f * s, (r10 - r01) / s};
    }
}
