package cc.recte.module.impl.cosmetic;

/**
 * A 3D affine transform. Every operation multiplies on the right, as on a matrix stack, so a chain of calls reads
 * from the outer frame to the inner one.
 */
final class Affine {
    private float m00 = 1, m01, m02, m03;
    private float m10, m11 = 1, m12, m13;
    private float m20, m21, m22 = 1, m23;

    Affine translate(float x, float y, float z) {
        m03 += m00 * x + m01 * y + m02 * z;
        m13 += m10 * x + m11 * y + m12 * z;
        m23 += m20 * x + m21 * y + m22 * z;
        return this;
    }

    Affine scale(float x, float y, float z) {
        m00 *= x;
        m10 *= x;
        m20 *= x;
        m01 *= y;
        m11 *= y;
        m21 *= y;
        m02 *= z;
        m12 *= z;
        m22 *= z;
        return this;
    }

    Affine scale(float factor) {
        return scale(factor, factor, factor);
    }

    /** Turns +Y toward +Z. */
    Affine rotateX(float radians) {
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
    Affine rotateY(float radians) {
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
    Affine rotateZ(float radians) {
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

    /** Writes the transformed point to out[offset..offset+2]. */
    void transform(float x, float y, float z, float[] out, int offset) {
        out[offset] = m00 * x + m01 * y + m02 * z + m03;
        out[offset + 1] = m10 * x + m11 * y + m12 * z + m13;
        out[offset + 2] = m20 * x + m21 * y + m22 * z + m23;
    }

    /** The transformed +Z axis, normalized, into out[0..2]. */
    void unitZ(float[] out) {
        float length = (float) Math.sqrt(m02 * m02 + m12 * m12 + m22 * m22);
        out[0] = m02 / length;
        out[1] = m12 / length;
        out[2] = m22 / length;
    }
}
