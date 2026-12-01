package cc.recte.module.impl.effect.finisher;

/**
 * A 3D affine transform for posing a model. Every operation multiplies on the right, as on a matrix stack, so a
 * chain of calls reads from the outer frame to the inner one. Rotations are counter-clockwise looking down their
 * axis toward the origin.
 */
final class Affine {
    private float m00 = 1, m01, m02, m03;
    private float m10, m11 = 1, m12, m13;
    private float m20, m21, m22 = 1, m23;

    Affine identity() {
        m00 = m11 = m22 = 1;
        m01 = m02 = m03 = m10 = m12 = m13 = m20 = m21 = m23 = 0;
        return this;
    }

    Affine set(Affine other) {
        m00 = other.m00;
        m01 = other.m01;
        m02 = other.m02;
        m03 = other.m03;
        m10 = other.m10;
        m11 = other.m11;
        m12 = other.m12;
        m13 = other.m13;
        m20 = other.m20;
        m21 = other.m21;
        m22 = other.m22;
        m23 = other.m23;
        return this;
    }

    Affine translate(double x, double y, double z) {
        m03 += (float) (m00 * x + m01 * y + m02 * z);
        m13 += (float) (m10 * x + m11 * y + m12 * z);
        m23 += (float) (m20 * x + m21 * y + m22 * z);
        return this;
    }

    /** Turns +Y toward +Z. */
    Affine rotateX(double radians) {
        float c = (float) Math.cos(radians);
        float s = (float) Math.sin(radians);
        float a = m01 * c + m02 * s;
        float b = m11 * c + m12 * s;
        float d = m21 * c + m22 * s;
        m02 = m02 * c - m01 * s;
        m12 = m12 * c - m11 * s;
        m22 = m22 * c - m21 * s;
        m01 = a;
        m11 = b;
        m21 = d;
        return this;
    }

    /** Turns +Z toward +X. */
    Affine rotateY(double radians) {
        float c = (float) Math.cos(radians);
        float s = (float) Math.sin(radians);
        float a = m00 * c - m02 * s;
        float b = m10 * c - m12 * s;
        float d = m20 * c - m22 * s;
        m02 = m00 * s + m02 * c;
        m12 = m10 * s + m12 * c;
        m22 = m20 * s + m22 * c;
        m00 = a;
        m10 = b;
        m20 = d;
        return this;
    }

    /** Turns +X toward +Y. */
    Affine rotateZ(double radians) {
        float c = (float) Math.cos(radians);
        float s = (float) Math.sin(radians);
        float a = m00 * c + m01 * s;
        float b = m10 * c + m11 * s;
        float d = m20 * c + m21 * s;
        m01 = m01 * c - m00 * s;
        m11 = m11 * c - m10 * s;
        m21 = m21 * c - m20 * s;
        m00 = a;
        m10 = b;
        m20 = d;
        return this;
    }

    /**
     * The shortest turn taking the direction (ax, ay, az) to (bx, by, bz); both must be unit vectors. Opposite
     * directions turn half a circle about an axis across them.
     */
    Affine rotateTo(double ax, double ay, double az, double bx, double by, double bz) {
        double c = ax * bx + ay * by + az * bz;
        double vx = ay * bz - az * by;
        double vy = az * bx - ax * bz;
        double vz = ax * by - ay * bx;
        if (c < -0.999999) {
            // Any axis across a works: a crossed with X, or with Y when a lies close to X.
            boolean nearX = Math.abs(ax) > 0.9;
            vx = nearX ? -az : 0;
            vy = nearX ? 0 : az;
            vz = nearX ? ax : -ay;
            double length = Math.sqrt(vx * vx + vy * vy + vz * vz);
            vx /= length;
            vy /= length;
            vz /= length;
            return multiply(2 * vx * vx - 1, 2 * vx * vy, 2 * vx * vz,
                    2 * vy * vx, 2 * vy * vy - 1, 2 * vy * vz,
                    2 * vz * vx, 2 * vz * vy, 2 * vz * vz - 1);
        }
        double k = 1 / (1 + c);
        return multiply(c + vx * vx * k, vx * vy * k - vz, vx * vz * k + vy,
                vy * vx * k + vz, c + vy * vy * k, vy * vz * k - vx,
                vz * vx * k - vy, vz * vy * k + vx, c + vz * vz * k);
    }

    /** The transformed point, into {@code out} at {@code offset}. */
    void transform(double x, double y, double z, float[] out, int offset) {
        out[offset] = (float) (m00 * x + m01 * y + m02 * z + m03);
        out[offset + 1] = (float) (m10 * x + m11 * y + m12 * z + m13);
        out[offset + 2] = (float) (m20 * x + m21 * y + m22 * z + m23);
    }

    private Affine multiply(double r00, double r01, double r02, double r10, double r11, double r12,
                            double r20, double r21, double r22) {
        float a0 = (float) (m00 * r00 + m01 * r10 + m02 * r20);
        float a1 = (float) (m00 * r01 + m01 * r11 + m02 * r21);
        float a2 = (float) (m00 * r02 + m01 * r12 + m02 * r22);
        float b0 = (float) (m10 * r00 + m11 * r10 + m12 * r20);
        float b1 = (float) (m10 * r01 + m11 * r11 + m12 * r21);
        float b2 = (float) (m10 * r02 + m11 * r12 + m12 * r22);
        float d0 = (float) (m20 * r00 + m21 * r10 + m22 * r20);
        float d1 = (float) (m20 * r01 + m21 * r11 + m22 * r21);
        float d2 = (float) (m20 * r02 + m21 * r12 + m22 * r22);
        m00 = a0;
        m01 = a1;
        m02 = a2;
        m10 = b0;
        m11 = b1;
        m12 = b2;
        m20 = d0;
        m21 = d1;
        m22 = d2;
        return this;
    }
}
