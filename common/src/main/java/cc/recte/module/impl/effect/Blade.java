package cc.recte.module.impl.effect;

/** Finds the line of a blade among the corners of an item model's edge faces. */
public final class Blade {
    private Blade() {
    }

    /**
     * Fits the main axis through {@code count} points (x, y, z triples) and writes the blade's root, a point on
     * the axis about halfway along it, and its tip, the mean of the points at the upper end, to {@code out} as
     * root x, y, z then tip x, y, z. Returns false when the points span less than 0.1 along the axis.
     */
    public static boolean fit(float[] points, int count, float[] out) {
        if (count < 2) {
            return false;
        }
        double cx = 0;
        double cy = 0;
        double cz = 0;
        for (int i = 0; i < count; i++) {
            cx += points[i * 3];
            cy += points[i * 3 + 1];
            cz += points[i * 3 + 2];
        }
        cx /= count;
        cy /= count;
        cz /= count;
        double xx = 0;
        double xy = 0;
        double xz = 0;
        double yy = 0;
        double yz = 0;
        double zz = 0;
        for (int i = 0; i < count; i++) {
            double dx = points[i * 3] - cx;
            double dy = points[i * 3 + 1] - cy;
            double dz = points[i * 3 + 2] - cz;
            xx += dx * dx;
            xy += dx * dy;
            xz += dx * dz;
            yy += dy * dy;
            yz += dy * dz;
            zz += dz * dz;
        }
        // Power iteration from roughly up the blade of a sword held in a 16x16 item texture.
        double length = Math.sqrt(0.6 * 0.6 + 1.0 + 0.05 * 0.05);
        double vx = 0.6 / length;
        double vy = 1.0 / length;
        double vz = 0.05 / length;
        for (int iteration = 0; iteration < 12; iteration++) {
            double wx = xx * vx + xy * vy + xz * vz;
            double wy = xy * vx + yy * vy + yz * vz;
            double wz = xz * vx + yz * vy + zz * vz;
            double norm = wx * wx + wy * wy + wz * wz;
            if (norm < 1e-12) {
                return false;
            }
            norm = Math.sqrt(norm);
            vx = wx / norm;
            vy = wy / norm;
            vz = wz / norm;
        }
        if (vy < 0) {
            vx = -vx;
            vy = -vy;
            vz = -vz;
        }
        double min = Double.MAX_VALUE;
        double max = -Double.MAX_VALUE;
        for (int i = 0; i < count; i++) {
            double t = (points[i * 3] - cx) * vx + (points[i * 3 + 1] - cy) * vy + (points[i * 3 + 2] - cz) * vz;
            min = Math.min(min, t);
            max = Math.max(max, t);
        }
        double extent = max - min;
        if (extent < 0.1) {
            return false;
        }
        double tipX = 0;
        double tipY = 0;
        double tipZ = 0;
        int tips = 0;
        for (int i = 0; i < count; i++) {
            double t = (points[i * 3] - cx) * vx + (points[i * 3 + 1] - cy) * vy + (points[i * 3 + 2] - cz) * vz;
            if (t >= max - 0.025 * extent) {
                tipX += points[i * 3];
                tipY += points[i * 3 + 1];
                tipZ += points[i * 3 + 2];
                tips++;
            }
        }
        double along = min + 0.48 * extent;
        out[0] = (float) (cx + vx * along);
        out[1] = (float) (cy + vy * along);
        out[2] = (float) (cz + vz * along);
        out[3] = (float) (tipX / tips);
        out[4] = (float) (tipY / tips);
        out[5] = (float) (tipZ / tips);
        return true;
    }
}
