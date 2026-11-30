package cc.recte.module.impl.cosmetic;

/**
 * A 3D affine transform. Every operation multiplies on the right, as on a matrix stack, so a chain of calls reads
 * from the outer frame to the inner one.
 */
final class Affine {
    private float m00 = 1, m01, m02, m03;
    private float m10, m11 = 1, m12, m13;
    private float m20, m21, m22 = 1, m23;

    Affine copy() {
        Affine copy = new Affine();
        copy.m00 = m00;
        copy.m01 = m01;
        copy.m02 = m02;
        copy.m03 = m03;
        copy.m10 = m10;
        copy.m11 = m11;
        copy.m12 = m12;
        copy.m13 = m13;
        copy.m20 = m20;
        copy.m21 = m21;
        copy.m22 = m22;
        copy.m23 = m23;
        return copy;
    }

    /** Applies other inside this transform: this = this * other. */
    Affine multiply(Affine other) {
        float a00 = m00 * other.m00 + m01 * other.m10 + m02 * other.m20;
        float a01 = m00 * other.m01 + m01 * other.m11 + m02 * other.m21;
        float a02 = m00 * other.m02 + m01 * other.m12 + m02 * other.m22;
        float a03 = m00 * other.m03 + m01 * other.m13 + m02 * other.m23 + m03;
        float a10 = m10 * other.m00 + m11 * other.m10 + m12 * other.m20;
        float a11 = m10 * other.m01 + m11 * other.m11 + m12 * other.m21;
        float a12 = m10 * other.m02 + m11 * other.m12 + m12 * other.m22;
        float a13 = m10 * other.m03 + m11 * other.m13 + m12 * other.m23 + m13;
        float a20 = m20 * other.m00 + m21 * other.m10 + m22 * other.m20;
        float a21 = m20 * other.m01 + m21 * other.m11 + m22 * other.m21;
        float a22 = m20 * other.m02 + m21 * other.m12 + m22 * other.m22;
        float a23 = m20 * other.m03 + m21 * other.m13 + m22 * other.m23 + m23;
        m00 = a00;
        m01 = a01;
        m02 = a02;
        m03 = a03;
        m10 = a10;
        m11 = a11;
        m12 = a12;
        m13 = a13;
        m20 = a20;
        m21 = a21;
        m22 = a22;
        m23 = a23;
        return this;
    }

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
