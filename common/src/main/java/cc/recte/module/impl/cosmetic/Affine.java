package cc.recte.module.impl.cosmetic;

import cc.recte.module.impl.player.Transform;

/**
 * A 3D affine transform. Every operation multiplies on the right, as on a matrix stack, so a chain of calls reads
 * from the outer frame to the inner one.
 */
final class Affine {
    private float m00 = 1, m01, m02, m03;
    private float m10, m11 = 1, m12, m13;
    private float m20, m21, m22 = 1, m23;

    Affine copy() {
        return new Affine().set(this);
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

    Affine set(Transform transform) {
        m00 = transform.get(0, 0);
        m01 = transform.get(0, 1);
        m02 = transform.get(0, 2);
        m03 = transform.get(0, 3);
        m10 = transform.get(1, 0);
        m11 = transform.get(1, 1);
        m12 = transform.get(1, 2);
        m13 = transform.get(1, 3);
        m20 = transform.get(2, 0);
        m21 = transform.get(2, 1);
        m22 = transform.get(2, 2);
        m23 = transform.get(2, 3);
        return this;
    }

    Affine identity() {
        m00 = m11 = m22 = 1;
        m01 = m02 = m03 = m10 = m12 = m13 = m20 = m21 = m23 = 0;
        return this;
    }

    /** this = T(translation) * R(rotation) * S(scale), for a unit rotation. */
    Affine translationRotateScale(float tx, float ty, float tz, Quaternion rotation, float sx, float sy, float sz) {
        float x = rotation.x;
        float y = rotation.y;
        float z = rotation.z;
        float w = rotation.w;
        m00 = (1 - 2 * (y * y + z * z)) * sx;
        m10 = 2 * (x * y + z * w) * sx;
        m20 = 2 * (x * z - y * w) * sx;
        m01 = 2 * (x * y - z * w) * sy;
        m11 = (1 - 2 * (z * z + x * x)) * sy;
        m21 = 2 * (y * z + x * w) * sy;
        m02 = 2 * (x * z + y * w) * sz;
        m12 = 2 * (y * z - x * w) * sz;
        m22 = (1 - 2 * (y * y + x * x)) * sz;
        m03 = tx;
        m13 = ty;
        m23 = tz;
        return this;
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

    /** this = this * R(rotation), with the rotation scaled by its squared norm if it is not unit length. */
    Affine rotate(Quaternion rotation) {
        float x = rotation.x;
        float y = rotation.y;
        float z = rotation.z;
        float w = rotation.w;
        float r00 = w * w + x * x - y * y - z * z;
        float r10 = 2 * (x * y + z * w);
        float r20 = 2 * (x * z - y * w);
        float r01 = 2 * (x * y - z * w);
        float r11 = w * w - x * x + y * y - z * z;
        float r21 = 2 * (y * z + x * w);
        float r02 = 2 * (x * z + y * w);
        float r12 = 2 * (y * z - x * w);
        float r22 = w * w - x * x - y * y + z * z;
        float a00 = m00 * r00 + m01 * r10 + m02 * r20;
        float a01 = m00 * r01 + m01 * r11 + m02 * r21;
        float a02 = m00 * r02 + m01 * r12 + m02 * r22;
        float a10 = m10 * r00 + m11 * r10 + m12 * r20;
        float a11 = m10 * r01 + m11 * r11 + m12 * r21;
        float a12 = m10 * r02 + m11 * r12 + m12 * r22;
        float a20 = m20 * r00 + m21 * r10 + m22 * r20;
        float a21 = m20 * r01 + m21 * r11 + m22 * r21;
        float a22 = m20 * r02 + m21 * r12 + m22 * r22;
        m00 = a00;
        m01 = a01;
        m02 = a02;
        m10 = a10;
        m11 = a11;
        m12 = a12;
        m20 = a20;
        m21 = a21;
        m22 = a22;
        return this;
    }

    Affine invert() {
        float c00 = m11 * m22 - m12 * m21;
        float c01 = m12 * m20 - m10 * m22;
        float c02 = m10 * m21 - m11 * m20;
        float inverseDeterminant = 1 / (m00 * c00 + m01 * c01 + m02 * c02);
        float i00 = c00 * inverseDeterminant;
        float i01 = (m02 * m21 - m01 * m22) * inverseDeterminant;
        float i02 = (m01 * m12 - m02 * m11) * inverseDeterminant;
        float i10 = c01 * inverseDeterminant;
        float i11 = (m00 * m22 - m02 * m20) * inverseDeterminant;
        float i12 = (m02 * m10 - m00 * m12) * inverseDeterminant;
        float i20 = c02 * inverseDeterminant;
        float i21 = (m01 * m20 - m00 * m21) * inverseDeterminant;
        float i22 = (m00 * m11 - m01 * m10) * inverseDeterminant;
        float tx = -(i00 * m03 + i01 * m13 + i02 * m23);
        float ty = -(i10 * m03 + i11 * m13 + i12 * m23);
        float tz = -(i20 * m03 + i21 * m13 + i22 * m23);
        m00 = i00;
        m01 = i01;
        m02 = i02;
        m03 = tx;
        m10 = i10;
        m11 = i11;
        m12 = i12;
        m13 = ty;
        m20 = i20;
        m21 = i21;
        m22 = i22;
        m23 = tz;
        return this;
    }

    float translationX() {
        return m03;
    }

    float translationY() {
        return m13;
    }

    float translationZ() {
        return m23;
    }

    /** The rotation part, read after normalizing each axis, into out. */
    Quaternion rotation(Quaternion out) {
        float sx = (float) Math.sqrt(m00 * m00 + m10 * m10 + m20 * m20);
        float sy = (float) Math.sqrt(m01 * m01 + m11 * m11 + m21 * m21);
        float sz = (float) Math.sqrt(m02 * m02 + m12 * m12 + m22 * m22);
        return out.fromBasis(m00 / sx, m10 / sx, m20 / sx, m01 / sy, m11 / sy, m21 / sy, m02 / sz, m12 / sz,
                m22 / sz);
    }

    /** The length of each transformed axis into out[0..2]. */
    void axisLengths(float[] out) {
        out[0] = (float) Math.sqrt(m00 * m00 + m10 * m10 + m20 * m20);
        out[1] = (float) Math.sqrt(m01 * m01 + m11 * m11 + m21 * m21);
        out[2] = (float) Math.sqrt(m02 * m02 + m12 * m12 + m22 * m22);
    }

    /** Writes the transformed point to out[offset..offset+2]. */
    void transform(float x, float y, float z, float[] out, int offset) {
        out[offset] = m00 * x + m01 * y + m02 * z + m03;
        out[offset + 1] = m10 * x + m11 * y + m12 * z + m13;
        out[offset + 2] = m20 * x + m21 * y + m22 * z + m23;
    }

    /** Writes the transformed direction, without the translation, to out[0..2]. */
    void transformDirection(float x, float y, float z, float[] out) {
        out[0] = m00 * x + m01 * y + m02 * z;
        out[1] = m10 * x + m11 * y + m12 * z;
        out[2] = m20 * x + m21 * y + m22 * z;
    }

    /** The 16 values in OpenGL's column-major order, as glMultMatrix and JOML read them. */
    void columnMajor(float[] out) {
        out[0] = m00;
        out[1] = m10;
        out[2] = m20;
        out[3] = 0;
        out[4] = m01;
        out[5] = m11;
        out[6] = m21;
        out[7] = 0;
        out[8] = m02;
        out[9] = m12;
        out[10] = m22;
        out[11] = 0;
        out[12] = m03;
        out[13] = m13;
        out[14] = m23;
        out[15] = 1;
    }

    /** The transformed +Z axis, normalized, into out[0..2]. */
    void unitZ(float[] out) {
        float length = (float) Math.sqrt(m02 * m02 + m12 * m12 + m22 * m22);
        out[0] = m02 / length;
        out[1] = m12 / length;
        out[2] = m22 / length;
    }
}
