package cc.recte.module.impl.anim;

/**
 * Money Spread's fans of bills: seven curled bills per hand that fan open with the prop's spread channel and
 * flutter with the loop. Quads are four vertices of {@link #STRIDE} floats: position in blocks from the hand's
 * pivot, uv into the bill atlas (front art on the left half, back art on the right), normal, and a grey shade.
 */
public final class CashFan {
    public static final int STRIDE = 9;
    private static final int BILLS = 7;
    private static final int STATIONS = 5;
    private static final float LENGTH = 0.4f;
    private static final float HALF_WIDTH = 0.0870117f;
    private static final float HALF_THICKNESS = 0.000825f;
    /** Bill art inside the 1056 x 256 source atlas, whose proportions the shipped reduction keeps. */
    private static final float ATLAS_WIDTH = 1056f;
    private static final float ATLAS_HEIGHT = 256f;
    /** Quads per bill: front, back and two edges for each of four segments, and the two end caps. */
    private static final int FACES = 18;

    private CashFan() {
    }

    /** One hand's fan: {@code right} for the right hand. The spread fans the bills open (0 is closed). */
    public static float[] mesh(boolean right, float pitch, float yaw, float roll, float spread, float scale,
                               float cycle) {
        float side = right ? 1f : -1f;
        Affine rotation = new Affine();
        rotation.rotateZyx(side * roll, side * yaw, pitch);
        float phase = (float) (4 * Math.PI * cycle);
        float open = Math.max(0f, Math.min(1f, spread));
        float curl = 0.0375f * (1f + 0.15f * (float) Math.sin(phase + 1.3f));
        float[] out = new float[BILLS * FACES * 4 * STRIDE];
        int at = 0;
        float[][] bill = new float[STATIONS * 4][];
        float[] slope = new float[STATIONS];
        for (int k = 0; k < BILLS; k++) {
            float angle = -0.38f + spread * k / 6f + 0.035f * open * (float) Math.sin(phase - 0.9f * k);
            float sin = (float) Math.sin(angle);
            float cos = (float) Math.cos(angle);
            for (int j = 0; j < STATIONS; j++) {
                float along = 0.103125f * j - 0.0125f;
                float t = Math.max(0f, along / LENGTH);
                float height = 0.2375f - 0.006f * k - curl * t * t;
                slope[j] = along > 0 ? -2f * curl * t / LENGTH : 0f;
                for (int m = 0; m < 4; m++) {
                    bill[4 * j + m] = new float[]{along, m % 2 == 0 ? -HALF_WIDTH : HALF_WIDTH,
                            m < 2 ? height + HALF_THICKNESS : height - HALF_THICKNESS};
                }
            }
            float dim = 1f - 0.03f * k;
            for (int face = 0; face < FACES; face++) {
                int[][] corners = corners(face);
                boolean edge = face >= 16 || face % 4 >= 2;
                float[] faceNormal = null;
                if (edge) {
                    float[] a = bill[index(corners[0])];
                    float[] b = bill[index(corners[1])];
                    float[] c = bill[index(corners[2])];
                    faceNormal = toFan(side, sin, cos, cross(b[0] - a[0], b[1] - a[1], b[2] - a[2],
                            c[0] - a[0], c[1] - a[1], c[2] - a[2]));
                }
                boolean front = !edge && face % 4 == 0;
                for (int[] corner : corners) {
                    int station = corner[0];
                    float[] point = bill[index(corner)];
                    float[] fan = toFan(side, sin, cos, point);
                    float[] placed = rotation.direction(fan[0], fan[1], fan[2]);
                    out[at] = -side / 16f + scale * placed[0];
                    out[at + 1] = 8.5f / 16f + scale * placed[1];
                    out[at + 2] = scale * placed[2];
                    if (edge) {
                        out[at + 3] = 1.5f / ATLAS_WIDTH;
                        out[at + 4] = 1.5f / ATLAS_HEIGHT;
                    } else {
                        out[at + 3] = (front ? 8.5f + 127.75f * station : 536.5f + 127.75f * (4 - station))
                                / ATLAS_WIDTH;
                        out[at + 4] = (corner[1] % 2 == 1 ? 20.5f : 235.5f) / ATLAS_HEIGHT;
                    }
                    float[] normal = faceNormal;
                    if (normal == null) {
                        float sigma = front ? 1f : -1f;
                        normal = new float[]{sigma * slope[station] * side * sin, sigma,
                                sigma * slope[station] * cos};
                    }
                    float[] turned = unit(rotation.direction(normal[0], normal[1], normal[2]));
                    out[at + 5] = turned[0];
                    out[at + 6] = turned[1];
                    out[at + 7] = turned[2];
                    float shade = edge ? 0.9f : 0.8f + 0.2f * Math.max(0f, Math.min(1f, point[0] / LENGTH));
                    out[at + 8] = shade * dim;
                    at += STRIDE;
                }
            }
        }
        return out;
    }

    /** The (station, corner) pairs of a face, wound outward. */
    private static int[][] corners(int face) {
        if (face == 16) {
            return new int[][]{{0, 0}, {0, 1}, {0, 3}, {0, 2}};
        }
        if (face == 17) {
            return new int[][]{{4, 2}, {4, 3}, {4, 1}, {4, 0}};
        }
        int i = face / 4;
        switch (face % 4) {
            case 0:
                return new int[][]{{i, 0}, {i + 1, 0}, {i + 1, 1}, {i, 1}};
            case 1:
                return new int[][]{{i, 3}, {i + 1, 3}, {i + 1, 2}, {i, 2}};
            case 2:
                return new int[][]{{i, 1}, {i + 1, 1}, {i + 1, 3}, {i, 3}};
            default:
                return new int[][]{{i, 2}, {i + 1, 2}, {i + 1, 0}, {i, 0}};
        }
    }

    private static int index(int[] corner) {
        return 4 * corner[0] + corner[1];
    }

    /** From a bill's own axes (along, across, through) into the fan, turned by the bill's angle. */
    private static float[] toFan(float side, float sin, float cos, float[] v) {
        return new float[]{-side * sin * v[0] - cos * v[1], v[2], -cos * v[0] + side * sin * v[1]};
    }

    private static float[] cross(float ax, float ay, float az, float bx, float by, float bz) {
        return new float[]{ay * bz - az * by, az * bx - ax * bz, ax * by - ay * bx};
    }

    private static float[] unit(float[] v) {
        float length = (float) Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
        return length < 1.0E-12f ? new float[]{0f, 1f, 0f} : new float[]{v[0] / length, v[1] / length, v[2] / length};
    }
}
