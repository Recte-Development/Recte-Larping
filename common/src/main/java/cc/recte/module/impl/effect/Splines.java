package cc.recte.module.impl.effect;

/** Curves through trail points. */
public final class Splines {
    private Splines() {
    }

    /**
     * The centripetal Catmull-Rom point (Barry-Goldman form, knots spaced by the square root of the distance)
     * at {@code u} in 0..1 between p1 and p2, written to {@code out}. Falls back to a straight line between p1
     * and p2 when two neighbouring points coincide.
     */
    public static void centripetal(double x0, double y0, double z0, double x1, double y1, double z1,
                                   double x2, double y2, double z2, double x3, double y3, double z3,
                                   double u, double[] out) {
        double t1 = knot(x0, y0, z0, x1, y1, z1);
        double t2 = t1 + knot(x1, y1, z1, x2, y2, z2);
        double t3 = t2 + knot(x2, y2, z2, x3, y3, z3);
        if (t1 < 1e-6 || t2 - t1 < 1e-6 || t3 - t2 < 1e-6) {
            out[0] = x1 + (x2 - x1) * u;
            out[1] = y1 + (y2 - y1) * u;
            out[2] = z1 + (z2 - z1) * u;
            return;
        }
        double t = t1 + (t2 - t1) * u;
        out[0] = blend(x0, x1, x2, x3, t, t1, t2, t3);
        out[1] = blend(y0, y1, y2, y3, t, t1, t2, t3);
        out[2] = blend(z0, z1, z2, z3, t, t1, t2, t3);
    }

    private static double knot(double ax, double ay, double az, double bx, double by, double bz) {
        double dx = bx - ax;
        double dy = by - ay;
        double dz = bz - az;
        return Math.sqrt(Math.sqrt(dx * dx + dy * dy + dz * dz));
    }

    private static double blend(double p0, double p1, double p2, double p3, double t, double t1, double t2, double t3) {
        double a1 = (t1 - t) / t1 * p0 + t / t1 * p1;
        double a2 = (t2 - t) / (t2 - t1) * p1 + (t - t1) / (t2 - t1) * p2;
        double a3 = (t3 - t) / (t3 - t2) * p2 + (t - t2) / (t3 - t2) * p3;
        double b1 = (t2 - t) / t2 * a1 + t / t2 * a2;
        double b2 = (t3 - t) / (t3 - t1) * a2 + (t - t1) / (t3 - t1) * a3;
        return (t2 - t) / (t2 - t1) * b1 + (t - t1) / (t2 - t1) * b2;
    }
}
