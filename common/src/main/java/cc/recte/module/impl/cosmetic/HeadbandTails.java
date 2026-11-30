package cc.recte.module.impl.cosmetic;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * The two tails of one wearer's headband: nine nodes each, the first two pinned to the knot behind the head, the
 * rest simulated in world space with Verlet steps of 1/240 s, so they swing, trail and flutter with the wearer's
 * motion and lie against the head instead of passing through it. The left tail (k = 0) is 10% longer than the
 * right. Teleports, gaps of more than a quarter second and time running backward drop them back to hanging.
 */
public final class HeadbandTails {
    private static final Logger LOGGER = LogManager.getLogger(HeadbandTails.class);
    private static final double STEP = 1 / 240.0;
    private static final int MAX_SUBSTEPS = 30;
    private static final int ITERATIONS = 8;
    private static final double GRAVITY = 20;
    private static final double DAMP = Math.exp(-3.2 * STEP);
    private static final int NODES = 9;
    /** The head as the tails see it, in head-part space, a little larger than the head. */
    private static final double BOX_HALF = 0.2875;
    private static final double BOX_TOP = -0.5375;
    private static final double BOX_BOTTOM = 0.0375;

    private final double[][][] nodes = new double[2][NODES][3];
    private final double[][][] previous = new double[2][NODES][3];
    private final boolean[][] hit = new boolean[2][NODES];
    private final double[] phase = {0.0, 1.7};
    private final float[][][] out = new float[2][NODES][3];
    private final double[] current = new double[12];
    private final double[] currentInverse = new double[12];
    private final double[] last = new double[12];
    private final double[] sub = new double[12];
    private final double[] subInverse = new double[12];
    private final double[] lastSubInverse = new double[12];
    private final double[] camera = new double[3];
    private final double[] lastCamera = new double[3];
    private final double[] subCamera = new double[3];
    private final double[] lastSubCamera = new double[3];
    private final double[][][] anchors = new double[2][2][3];
    private final double[] lastKnot = new double[3];
    private final double[] gravity = new double[3];
    private final double[] axis = new double[3];
    private double scale;
    private double length;
    private double frameTime = Double.NaN;
    private double simTime;
    private boolean ready;

    /** The tails' points this frame in head-part space: [tail][node][x, y, z]; nodes 0 and 1 sit at the knot. */
    float[][][] points() {
        return out;
    }

    boolean isReady() {
        return ready;
    }

    /**
     * Advances the tails to time T. headToWorld maps head-part space to camera-relative world space as a row-major
     * 3x4 matrix; camera is the camera's world position; gravity points down in world space.
     */
    public void update(double time, double[] headToWorld, double cameraX, double cameraY, double cameraZ,
            double gravityX, double gravityY, double gravityZ, double tailLength) {
        double headScale = Math.sqrt(headToWorld[0] * headToWorld[0] + headToWorld[4] * headToWorld[4]
                + headToWorld[8] * headToWorld[8]);
        double gravityLength = Math.sqrt(gravityX * gravityX + gravityY * gravityY + gravityZ * gravityZ);
        if (!(headScale > 1e-6) || Double.isInfinite(headScale) || !(gravityLength > 1e-9)
                || !(Math.abs(determinant(headToWorld)) > 1e-18)) {
            return;
        }
        scale = headScale;
        length = tailLength;
        gravity[0] = gravityX / gravityLength;
        gravity[1] = gravityY / gravityLength;
        gravity[2] = gravityZ / gravityLength;
        System.arraycopy(headToWorld, 0, current, 0, 12);
        invert(current, currentInverse);
        camera[0] = cameraX;
        camera[1] = cameraY;
        camera[2] = cameraZ;
        for (int k = 0; k < 2; k++) {
            for (int j = 0; j < 2; j++) {
                anchor(current, camera, k, j, anchors[k][j]);
            }
        }
        double dt = time - frameTime;
        if (ready && dt > -0.25 && dt <= 0.25
                && distanceSquared(anchors[0][0], lastKnot) <= 4 * scale * scale) {
            if (dt > 0) {
                axis[0] = current[0] / scale;
                axis[1] = current[4] / scale;
                axis[2] = current[8] / scale;
                for (int n = 0; simTime + STEP <= time && n < MAX_SUBSTEPS; n++) {
                    double stepTime = simTime + STEP;
                    double w = Math.max(0, Math.min(1, (stepTime - frameTime) / dt));
                    System.arraycopy(subInverse, 0, lastSubInverse, 0, 12);
                    System.arraycopy(subCamera, 0, lastSubCamera, 0, 3);
                    for (int i = 0; i < 12; i++) {
                        sub[i] = last[i] + (current[i] - last[i]) * w;
                    }
                    invert(sub, subInverse);
                    for (int i = 0; i < 3; i++) {
                        subCamera[i] = lastCamera[i] + (camera[i] - lastCamera[i]) * w;
                    }
                    for (int k = 0; k < 2; k++) {
                        for (int j = 0; j < 2; j++) {
                            anchor(sub, subCamera, k, j, nodes[k][j]);
                            System.arraycopy(nodes[k][j], 0, previous[k][j], 0, 3);
                        }
                    }
                    integrate();
                    for (int iteration = 0; iteration < ITERATIONS; iteration++) {
                        constrain();
                        collide();
                    }
                    friction();
                    simTime = stepTime;
                }
                if (simTime + STEP <= time) {
                    simTime = time;
                }
                frameTime = time;
                System.arraycopy(current, 0, last, 0, 12);
                System.arraycopy(camera, 0, lastCamera, 0, 3);
                System.arraycopy(anchors[0][0], 0, lastKnot, 0, 3);
            }
            output(Math.max(0, Math.min(1, (time - simTime) / STEP)));
            return;
        }
        start();
        frameTime = simTime = time;
        System.arraycopy(current, 0, last, 0, 12);
        System.arraycopy(camera, 0, lastCamera, 0, 3);
        System.arraycopy(anchors[0][0], 0, lastKnot, 0, 3);
        output(0);
    }

    private double segment(int tail) {
        return length * (tail == 0 ? 1.0 : 0.9) / 8;
    }

    /** The knot (node 0) and the first node out of it, in world space through the given matrix. */
    private void anchor(double[] matrix, double[] cameraAt, int tail, int node, double[] result) {
        double side = tail == 0 ? 1 : -1;
        double x = 0.012 * side;
        double y = -0.357;
        double z = 0.3105 + 0.004 * tail;
        if (node == 1) {
            double dx = 0.45 * side;
            double dy = 0.45;
            double dz = 0.84;
            double step = segment(tail) / Math.sqrt(dx * dx + dy * dy + dz * dz);
            x += dx * step;
            y += dy * step;
            z += dz * step;
        }
        transform(matrix, x, y, z, result);
        result[0] += cameraAt[0];
        result[1] += cameraAt[1];
        result[2] += cameraAt[2];
    }

    private void integrate() {
        double fall = GRAVITY * scale * STEP * STEP;
        for (int k = 0; k < 2; k++) {
            double travel = 0;
            for (int i = 2; i < NODES; i++) {
                travel += Math.sqrt(distanceSquared(nodes[k][i], previous[k][i]));
            }
            double speed = Math.min(travel / 7 / STEP / scale, 8);
            phase[k] += STEP * (8 + 2.5 * speed);
            for (int i = 2; i < NODES; i++) {
                double[] node = nodes[k][i];
                double[] before = nodes[k][i - 1];
                double ax = gravity[0] * fall;
                double ay = gravity[1] * fall;
                double az = gravity[2] * fall;
                double ex = node[0] - before[0];
                double ey = node[1] - before[1];
                double ez = node[2] - before[2];
                double cx = ey * axis[2] - ez * axis[1];
                double cy = ez * axis[0] - ex * axis[2];
                double cz = ex * axis[1] - ey * axis[0];
                double c = Math.sqrt(cx * cx + cy * cy + cz * cz);
                if (c > 1e-12) {
                    double flutter = (0.6 + 0.8 * speed) * scale * i / 8 * Math.sin(phase[k] - 1.1 * i) * STEP * STEP
                            / c;
                    ax += cx * flutter;
                    ay += cy * flutter;
                    az += cz * flutter;
                }
                double[] old = previous[k][i];
                for (int axisIndex = 0; axisIndex < 3; axisIndex++) {
                    double velocity = (node[axisIndex] - old[axisIndex]) * DAMP;
                    old[axisIndex] = node[axisIndex];
                    node[axisIndex] += velocity + (axisIndex == 0 ? ax : axisIndex == 1 ? ay : az);
                }
            }
        }
    }

    private void constrain() {
        for (int k = 0; k < 2; k++) {
            double rest = segment(k) * scale;
            for (int i = 2; i < NODES; i++) {
                link(k, i - 1, i, rest, false);
            }
            for (int i = 3; i < NODES; i++) {
                link(k, i - 2, i, 1.4 * rest, true);
            }
        }
    }

    private void link(int k, int a, int b, double rest, boolean minimumOnly) {
        double[] from = nodes[k][a];
        double[] to = nodes[k][b];
        double ex = to[0] - from[0];
        double ey = to[1] - from[1];
        double ez = to[2] - from[2];
        double distance = Math.sqrt(ex * ex + ey * ey + ez * ez);
        if (distance < 1e-12 || minimumOnly && distance >= rest) {
            return;
        }
        double correction = (distance - rest) / distance * (minimumOnly ? 0.5 : 1.0);
        if (a <= 1) {
            to[0] -= ex * correction;
            to[1] -= ey * correction;
            to[2] -= ez * correction;
        } else {
            to[0] -= ex * correction / 2;
            to[1] -= ey * correction / 2;
            to[2] -= ez * correction / 2;
            from[0] += ex * correction / 2;
            from[1] += ey * correction / 2;
            from[2] += ez * correction / 2;
        }
    }

    /** Pushes nodes inside the head out through the face they most recently came through. */
    private void collide() {
        double[] p = new double[3];
        double[] q = new double[3];
        for (int k = 0; k < 2; k++) {
            for (int i = 2; i < NODES; i++) {
                relative(subInverse, nodes[k][i], subCamera, p);
                if (!(Math.abs(p[0]) < BOX_HALF && Math.abs(p[2]) < BOX_HALF && p[1] > BOX_TOP && p[1] < BOX_BOTTOM)) {
                    continue;
                }
                relative(lastSubInverse, previous[k][i], lastSubCamera, q);
                double[] faces = overshoot(q);
                if (!(max(faces) > 0)) {
                    faces = overshoot(p);
                }
                int face = 0;
                for (int f = 1; f < 6; f++) {
                    if (faces[f] > faces[face]) {
                        face = f;
                    }
                }
                double[] limits = {BOX_HALF, -BOX_HALF, BOX_HALF, -BOX_HALF, BOX_BOTTOM, BOX_TOP};
                p[face < 2 ? 0 : face < 4 ? 2 : 1] = limits[face];
                transform(sub, p[0], p[1], p[2], nodes[k][i]);
                nodes[k][i][0] += subCamera[0];
                nodes[k][i][1] += subCamera[1];
                nodes[k][i][2] += subCamera[2];
                hit[k][i] = true;
            }
        }
    }

    private static double[] overshoot(double[] p) {
        return new double[] {p[0] - BOX_HALF, -BOX_HALF - p[0], p[2] - BOX_HALF, -BOX_HALF - p[2],
                p[1] - BOX_BOTTOM, BOX_TOP - p[1]};
    }

    private static double max(double[] values) {
        double result = values[0];
        for (double value : values) {
            result = Math.max(result, value);
        }
        return result;
    }

    /** Halves the speed of nodes that touched the head. */
    private void friction() {
        for (int k = 0; k < 2; k++) {
            for (int i = 0; i < NODES; i++) {
                if (hit[k][i]) {
                    hit[k][i] = false;
                    for (int a = 0; a < 3; a++) {
                        previous[k][i][a] += (nodes[k][i][a] - previous[k][i][a]) * 0.5;
                    }
                }
            }
        }
    }

    /** Hangs both tails straight down from the knot and settles them against the head. */
    private void start() {
        System.arraycopy(current, 0, sub, 0, 12);
        System.arraycopy(currentInverse, 0, subInverse, 0, 12);
        System.arraycopy(currentInverse, 0, lastSubInverse, 0, 12);
        System.arraycopy(camera, 0, subCamera, 0, 3);
        System.arraycopy(camera, 0, lastSubCamera, 0, 3);
        for (int k = 0; k < 2; k++) {
            System.arraycopy(anchors[k][0], 0, nodes[k][0], 0, 3);
            System.arraycopy(anchors[k][1], 0, nodes[k][1], 0, 3);
            double rest = segment(k) * scale;
            for (int i = 2; i < NODES; i++) {
                for (int a = 0; a < 3; a++) {
                    nodes[k][i][a] = nodes[k][1][a] + gravity[a] * rest * (i - 1);
                }
            }
        }
        for (int iteration = 0; iteration < ITERATIONS; iteration++) {
            copyNodesToPrevious();
            collide();
            constrain();
        }
        for (int k = 0; k < 2; k++) {
            for (int i = 0; i < NODES; i++) {
                hit[k][i] = false;
            }
        }
        copyNodesToPrevious();
        ready = true;
    }

    private void copyNodesToPrevious() {
        for (int k = 0; k < 2; k++) {
            for (int i = 0; i < NODES; i++) {
                System.arraycopy(nodes[k][i], 0, previous[k][i], 0, 3);
            }
        }
    }

    /** Between the last two steps by alpha, back in head-part space. */
    private void output(double alpha) {
        double[] world = new double[3];
        double[] local = new double[3];
        for (int k = 0; k < 2; k++) {
            for (int i = 0; i < NODES; i++) {
                for (int a = 0; a < 3; a++) {
                    world[a] = i < 2 ? anchors[k][i][a]
                            : nodes[k][i][a] + (nodes[k][i][a] - previous[k][i][a]) * alpha;
                }
                relative(currentInverse, world, camera, local);
                if (Double.isNaN(local[0] + local[1] + local[2]) || Double.isInfinite(local[0] + local[1] + local[2])) {
                    ready = false;
                    LOGGER.warn("Headband tails lost their place; restarting them");
                    return;
                }
                out[k][i][0] = (float) local[0];
                out[k][i][1] = (float) local[1];
                out[k][i][2] = (float) local[2];
            }
        }
    }

    /** The inverse matrix applied to (point - origin). */
    private static void relative(double[] inverse, double[] point, double[] origin, double[] result) {
        transform(inverse, point[0] - origin[0], point[1] - origin[1], point[2] - origin[2], result);
    }

    private static void transform(double[] m, double x, double y, double z, double[] result) {
        result[0] = m[0] * x + m[1] * y + m[2] * z + m[3];
        result[1] = m[4] * x + m[5] * y + m[6] * z + m[7];
        result[2] = m[8] * x + m[9] * y + m[10] * z + m[11];
    }

    private static double determinant(double[] m) {
        return m[0] * (m[5] * m[10] - m[6] * m[9]) - m[1] * (m[4] * m[10] - m[6] * m[8])
                + m[2] * (m[4] * m[9] - m[5] * m[8]);
    }

    private static void invert(double[] m, double[] result) {
        double det = determinant(m);
        double a = (m[5] * m[10] - m[6] * m[9]) / det;
        double b = (m[2] * m[9] - m[1] * m[10]) / det;
        double c = (m[1] * m[6] - m[2] * m[5]) / det;
        double d = (m[6] * m[8] - m[4] * m[10]) / det;
        double e = (m[0] * m[10] - m[2] * m[8]) / det;
        double f = (m[2] * m[4] - m[0] * m[6]) / det;
        double g = (m[4] * m[9] - m[5] * m[8]) / det;
        double h = (m[1] * m[8] - m[0] * m[9]) / det;
        double i = (m[0] * m[5] - m[1] * m[4]) / det;
        result[0] = a;
        result[1] = b;
        result[2] = c;
        result[4] = d;
        result[5] = e;
        result[6] = f;
        result[8] = g;
        result[9] = h;
        result[10] = i;
        result[3] = -(a * m[3] + b * m[7] + c * m[11]);
        result[7] = -(d * m[3] + e * m[7] + f * m[11]);
        result[11] = -(g * m[3] + h * m[7] + i * m[11]);
    }

    private static double distanceSquared(double[] a, double[] b) {
        double dx = a[0] - b[0];
        double dy = a[1] - b[1];
        double dz = a[2] - b[2];
        return dx * dx + dy * dy + dz * dz;
    }
}
