package cc.recte.module.impl.cosmetic;

/**
 * A rotation as a quaternion (x, y, z, w). Products compose like matrices: {@code a.mul(b)} rotates by b first, then
 * by a. Slerp follows JOML's, which the reference plays the knife clips with: the shortest arc, and a linear blend
 * when the two rotations nearly coincide.
 */
final class Quaternion {
    float x;
    float y;
    float z;
    float w = 1;

    Quaternion set(float x, float y, float z, float w) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.w = w;
        return this;
    }

    Quaternion set(Quaternion other) {
        return set(other.x, other.y, other.z, other.w);
    }

    /** Reads the rotation of a track frame: translation x, y, z, then the quaternion. */
    Quaternion frame(float[] frame) {
        return set(frame[3], frame[4], frame[5], frame[6]);
    }

    /** this = this * other. */
    Quaternion mul(Quaternion other) {
        return set(w * other.x + x * other.w + y * other.z - z * other.y,
                w * other.y - x * other.z + y * other.w + z * other.x,
                w * other.z + x * other.y - y * other.x + z * other.w,
                w * other.w - x * other.x - y * other.y - z * other.z);
    }

    /** this = other * this. */
    Quaternion premul(Quaternion other) {
        return set(other.w * x + other.x * w + other.y * z - other.z * y,
                other.w * y - other.x * z + other.y * w + other.z * x,
                other.w * z + other.x * y - other.y * x + other.z * w,
                other.w * w - other.x * x - other.y * y - other.z * z);
    }

    Quaternion conjugate() {
        return set(-x, -y, -z, w);
    }

    Quaternion invert() {
        float norm = x * x + y * y + z * z + w * w;
        return set(-x / norm, -y / norm, -z / norm, w / norm);
    }

    Quaternion normalize() {
        float length = (float) Math.sqrt(x * x + y * y + z * z + w * w);
        return set(x / length, y / length, z / length, w / length);
    }

    /** Mirrors the rotation across the YZ plane for side -1, as a left arm needs. */
    Quaternion mirror(int side) {
        return set(x, side * y, side * z, w);
    }

    /** Spherical interpolation toward target, falling back to a linear blend when the two nearly coincide. */
    Quaternion slerp(Quaternion target, float alpha) {
        float cos = x * target.x + y * target.y + z * target.z + w * target.w;
        float absCos = Math.abs(cos);
        float from;
        float to;
        if (1 - absCos > 1e-6f) {
            float sinSquared = 1 - absCos * absCos;
            float inverseSin = (float) (1 / Math.sqrt(sinSquared));
            float omega = (float) Math.atan2(sinSquared * inverseSin, absCos);
            from = (float) (Math.sin((1 - alpha) * omega) * inverseSin);
            to = (float) (Math.sin(alpha * omega) * inverseSin);
        } else {
            from = 1 - alpha;
            to = alpha;
        }
        if (cos < 0) {
            to = -to;
        }
        return set(from * x + to * target.x, from * y + to * target.y, from * z + to * target.z,
                from * w + to * target.w);
    }

    /** Turns angle radians about the axis, which need not be unit length. */
    Quaternion axisAngle(float axisX, float axisY, float axisZ, float angle) {
        float sin = (float) Math.sin(angle * 0.5);
        float length = (float) Math.sqrt(axisX * axisX + axisY * axisY + axisZ * axisZ);
        return set(axisX / length * sin, axisY / length * sin, axisZ / length * sin, (float) Math.cos(angle * 0.5));
    }

    /** Rotation by X, then Y, then Z about the rotated axes: the rotation matrix Rx * Ry * Rz. */
    Quaternion rotationXYZ(float angleX, float angleY, float angleZ) {
        float sx = (float) Math.sin(angleX * 0.5);
        float cx = (float) Math.cos(angleX * 0.5);
        float sy = (float) Math.sin(angleY * 0.5);
        float cy = (float) Math.cos(angleY * 0.5);
        float sz = (float) Math.sin(angleZ * 0.5);
        float cz = (float) Math.cos(angleZ * 0.5);
        float cycz = cy * cz;
        float sysz = sy * sz;
        float sycz = sy * cz;
        float cysz = cy * sz;
        return set(sx * cycz + cx * sysz, cx * sycz - sx * cysz, cx * cysz + sx * sycz, cx * cycz - sx * sysz);
    }

    /**
     * The rotation of an orthonormal basis, given as its three column vectors (the images of the x, y and z axes).
     */
    Quaternion fromBasis(float xx, float xy, float xz, float yx, float yy, float yz, float zx, float zy, float zz) {
        float trace = xx + yy + zz;
        if (trace >= 0) {
            float t = (float) Math.sqrt(trace + 1);
            float half = 0.5f / t;
            return set((yz - zy) * half, (zx - xz) * half, (xy - yx) * half, t * 0.5f);
        }
        if (xx >= yy && xx >= zz) {
            float t = (float) Math.sqrt(xx - (yy + zz) + 1);
            float half = 0.5f / t;
            return set(t * 0.5f, (yx + xy) * half, (xz + zx) * half, (yz - zy) * half);
        }
        if (yy > zz) {
            float t = (float) Math.sqrt(yy - (zz + xx) + 1);
            float half = 0.5f / t;
            return set((yx + xy) * half, t * 0.5f, (zy + yz) * half, (zx - xz) * half);
        }
        float t = (float) Math.sqrt(zz - (xx + yy) + 1);
        float half = 0.5f / t;
        return set((xz + zx) * half, (zy + yz) * half, t * 0.5f, (xy - yx) * half);
    }

    /** Rotates the vector into out[0..2]; works for quaternions that are not unit length. */
    void transform(float vx, float vy, float vz, float[] out) {
        float xx = x * x;
        float yy = y * y;
        float zz = z * z;
        float ww = w * w;
        float xy = x * y;
        float xz = x * z;
        float yz = y * z;
        float xw = x * w;
        float yw = y * w;
        float zw = z * w;
        float k = 1 / (xx + yy + zz + ww);
        out[0] = ((xx - yy - zz + ww) * vx + 2 * (xy - zw) * vy + 2 * (xz + yw) * vz) * k;
        out[1] = (2 * (xy + zw) * vx + (yy - xx - zz + ww) * vy + 2 * (yz - xw) * vz) * k;
        out[2] = (2 * (xz - yw) * vx + 2 * (yz + xw) * vy + (zz - xx - yy + ww) * vz) * k;
    }
}
