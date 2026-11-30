package cc.recte.module.impl.effect.finisher;

import cc.recte.module.impl.effect.BodyPart;
import cc.recte.module.impl.effect.EffectWorld;

/**
 * The six body parts flung loose: they fall under gravity, spin while flying, glance off walls and come to
 * rest on the ground. Moved at 20 Hz; drawn interpolated.
 */
final class Pieces {
    private static final float SECONDS = 0.05f;
    private static final float GRAVITY = 8.8f;
    /** Half the size of each part's box, for its collision rays. */
    private static final float[] HALF_SIZE = {0.46f, 0.47f, 0.42f, 0.42f, 0.42f, 0.42f};

    final double[] x = new double[6];
    final double[] y = new double[6];
    final double[] z = new double[6];
    private final double[] prevX = new double[6];
    private final double[] prevY = new double[6];
    private final double[] prevZ = new double[6];
    private final float[] vx = new float[6];
    private final float[] vy = new float[6];
    private final float[] vz = new float[6];
    private final float[] spin = new float[6];
    private final float[] prevSpin = new float[6];
    private final float[] spinRate = new float[6];
    final boolean[] landed = new boolean[6];
    boolean released;
    private final double[] hit = new double[6];

    /** Lets go of every part from its position, each with its own velocity and spin rate. */
    void release(int part, double px, double py, double pz, float velocityX, float velocityY, float velocityZ,
                 float spinPerSecond) {
        x[part] = prevX[part] = px;
        y[part] = prevY[part] = py;
        z[part] = prevZ[part] = pz;
        vx[part] = velocityX;
        vy[part] = velocityY;
        vz[part] = velocityZ;
        spinRate[part] = spinPerSecond;
        released = true;
    }

    void tick(EffectWorld world) {
        for (int i = 0; i < 6; i++) {
            prevX[i] = x[i];
            prevY[i] = y[i];
            prevZ[i] = z[i];
            prevSpin[i] = spin[i];
            if (landed[i]) {
                continue;
            }
            vy[i] -= GRAVITY * SECONDS;
            double nextX = x[i] + vx[i] * SECONDS;
            double nextY = y[i] + vy[i] * SECONDS;
            double nextZ = z[i] + vz[i] * SECONDS;
            float half = HALF_SIZE[i];
            // The bottom of the box, and its leading faces across and along.
            double best = Double.MAX_VALUE;
            double hitX = 0;
            double hitY = 0;
            double hitZ = 0;
            double normalX = 0;
            double normalY = 0;
            double normalZ = 0;
            double offsetX = 0;
            double offsetY = 0;
            double offsetZ = 0;
            for (int ray = 0; ray < 3; ray++) {
                double ox = ray == 1 ? Math.signum(vx[i]) * half : 0;
                double oy = ray == 0 ? -half : 0;
                double oz = ray == 2 ? Math.signum(vz[i]) * half : 0;
                if (ray > 0 && ox == 0 && oz == 0) {
                    continue;
                }
                if (world.raycast(x[i] + ox, y[i] + oy, z[i] + oz, nextX + ox, nextY + oy, nextZ + oz, hit)) {
                    double dx = hit[0] - (x[i] + ox);
                    double dy = hit[1] - (y[i] + oy);
                    double dz = hit[2] - (z[i] + oz);
                    double distance = dx * dx + dy * dy + dz * dz;
                    if (distance < best) {
                        best = distance;
                        hitX = hit[0];
                        hitY = hit[1];
                        hitZ = hit[2];
                        normalX = hit[3];
                        normalY = hit[4];
                        normalZ = hit[5];
                        offsetX = ox;
                        offsetY = oy;
                        offsetZ = oz;
                    }
                }
            }
            if (best == Double.MAX_VALUE) {
                x[i] = nextX;
                y[i] = nextY;
                z[i] = nextZ;
                spin[i] += SECONDS * spinRate[i];
                continue;
            }
            double push = half + 0.025 + offsetX * normalX + offsetY * normalY + offsetZ * normalZ;
            x[i] = hitX - offsetX + normalX * push;
            y[i] = hitY - offsetY + normalY * push;
            z[i] = hitZ - offsetZ + normalZ * push;
            if (normalY > 0.5) {
                landed[i] = true;
                vx[i] = vy[i] = vz[i] = 0f;
                y[i] = hitY + (i == BodyPart.HEAD.ordinal() ? 0.27 : 0.15);
            } else {
                vx[i] = 0f;
                vy[i] *= 0.85f;
                vz[i] = 0f;
                spin[i] += SECONDS * spinRate[i];
            }
        }
    }

    double x(int part, float partial) {
        return prevX[part] + (x[part] - prevX[part]) * partial;
    }

    double y(int part, float partial) {
        return prevY[part] + (y[part] - prevY[part]) * partial;
    }

    double z(int part, float partial) {
        return prevZ[part] + (z[part] - prevZ[part]) * partial;
    }

    float spin(int part, float partial) {
        return prevSpin[part] + (spin[part] - prevSpin[part]) * partial;
    }
}
