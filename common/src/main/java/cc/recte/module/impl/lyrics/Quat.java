package cc.recte.module.impl.lyrics;

/** A rotation as a unit quaternion, with the few operations the lyric planes need. Immutable. */
final class Quat {
    final double x;
    final double y;
    final double z;
    final double w;

    Quat(double x, double y, double z, double w) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.w = w;
    }

    /** This rotation applied after q, the product this * q. */
    Quat times(Quat q) {
        return new Quat(w * q.x + x * q.w + y * q.z - z * q.y,
                w * q.y - x * q.z + y * q.w + z * q.x,
                w * q.z + x * q.y - y * q.x + z * q.w,
                w * q.w - x * q.x - y * q.y - z * q.z);
    }

    /** This rotation after turning about the X, then the Y, then the Z axis: this * Rx * Ry * Rz. */
    Quat rotateXyz(double angleX, double angleY, double angleZ) {
        return times(new Quat(Math.sin(angleX / 2), 0, 0, Math.cos(angleX / 2)))
                .times(new Quat(0, Math.sin(angleY / 2), 0, Math.cos(angleY / 2)))
                .times(new Quat(0, 0, Math.sin(angleZ / 2), Math.cos(angleZ / 2)));
    }

    Quat normalized() {
        double length = Math.sqrt(x * x + y * y + z * z + w * w);
        return new Quat(x / length, y / length, z / length, w / length);
    }

    /** The vector rotated, as {x, y, z}. */
    double[] rotate(double vx, double vy, double vz) {
        double tx = 2 * (y * vz - z * vy);
        double ty = 2 * (z * vx - x * vz);
        double tz = 2 * (x * vy - y * vx);
        return new double[] {
                vx + w * tx + y * tz - z * ty,
                vy + w * ty + z * tx - x * tz,
                vz + w * tz + x * ty - y * tx
        };
    }
}
