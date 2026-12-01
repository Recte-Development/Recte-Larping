package cc.recte.module.impl.cosmetic;

import java.util.SplittableRandom;

/**
 * The fire that burns between one wearer's horns: up to {@link #MAX} soft flame particles, born around an emitter at
 * the head top and rising faster as they go, in world space so a moving wearer leaves them trailing. Outer flames
 * fade from the fire color toward the ember; inner ones start white-hot and cool through the core color. Fire Size
 * scales their spread, speed, lift and size; Fire Heat their speed and lift.
 */
public final class HornFire {
    static final int MAX = 288;
    private static final double OUTER_RATE = 72.25;
    private static final double INNER_RATE = 102;

    private final SplittableRandom random;
    private final double[] x = new double[MAX];
    private final double[] y = new double[MAX];
    private final double[] z = new double[MAX];
    private final double[] velocityX = new double[MAX];
    private final double[] velocityY = new double[MAX];
    private final double[] velocityZ = new double[MAX];
    private final float[] age = new float[MAX];
    private final float[] life = new float[MAX];
    private final float[] size = new float[MAX];
    private final float[] rotation = new float[MAX];
    private final float[] spin = new float[MAX];
    private final boolean[] inner = new boolean[MAX];
    private int count;
    private double lastTime = Double.NaN;
    private double lastX;
    private double lastY;
    private double lastZ;
    private double outerDebt;
    private double innerDebt;
    private double driftX;
    private double driftY;
    private double driftZ;

    /** Each wearer's fire takes its own seed, so two wearers never burn alike. */
    public HornFire(long seed) {
        random = new SplittableRandom(seed);
    }

    int count() {
        return count;
    }

    /**
     * Moves the fire to this frame with the emitter at (ex, ey, ez). A first call, time running backward, a gap of
     * more than a quarter second or an emitter jump of more than two blocks put the fire out and start it again.
     */
    public void update(double time, double ex, double ey, double ez, double scale, double heat) {
        double dt = time - lastTime;
        double moveX = ex - lastX;
        double moveY = ey - lastY;
        double moveZ = ez - lastZ;
        if (!(dt >= 0) || dt > 0.25 || moveX * moveX + moveY * moveY + moveZ * moveZ > 4) {
            count = 0;
            outerDebt = innerDebt = 0;
            driftX = driftY = driftZ = 0;
            lastTime = time;
            lastX = ex;
            lastY = ey;
            lastZ = ez;
            return;
        }
        if (dt == 0) {
            return;
        }
        double follow = 1 - Math.exp(-12 * dt);
        driftX += (moveX / dt - driftX) * follow;
        driftY += (moveY / dt - driftY) * follow;
        driftZ += (moveZ / dt - driftZ) * follow;
        double damp = Math.exp(-2.125 * dt);
        for (int i = 0; i < count; ) {
            age[i] += (float) dt;
            if (age[i] >= life[i]) {
                remove(i);
                continue;
            }
            double lift = (inner[i] ? 1.5895 : 1.156) * heat * scale * dt;
            velocityX[i] *= damp;
            velocityY[i] += lift;
            velocityZ[i] *= damp;
            x[i] += velocityX[i] * dt;
            y[i] += velocityY[i] * dt;
            z[i] += velocityZ[i] * dt;
            rotation[i] += spin[i] * (float) dt;
            i++;
        }
        outerDebt += OUTER_RATE * dt;
        innerDebt += INNER_RATE * dt;
        while (outerDebt >= 1 || innerDebt >= 1) {
            boolean isInner = innerDebt >= outerDebt;
            if (isInner) {
                innerDebt -= 1;
            } else {
                outerDebt -= 1;
            }
            if (count == MAX) {
                continue;
            }
            double along = random.nextDouble();
            double radius = (isInner ? 0.06 : 0.1) * scale * Math.sqrt(random.nextDouble());
            double angle = random.nextDouble() * Math.PI * 2;
            double speed = ((isInner ? 0.7225 : 0.6375) + random.nextDouble() * 0.255) * heat * scale;
            double side = (isInner ? 0.05 : 0.1) * scale * random.nextDouble();
            double lifetime = isInner ? 12 / 17.0 + random.nextDouble() * 5 / 17.0
                    : 9 / 17.0 + random.nextDouble() * 4 / 17.0;
            double particleSize = (isInner ? 0.19 : 0.34) * scale * (0.8 + random.nextDouble() * 0.4);
            double turn = random.nextDouble() * Math.PI * 2;
            double turnRate = (random.nextDouble() - 0.5) * 2.55;
            // Around the vertical axis: the first basis vector is +z, the second +x.
            double dirX = Math.sin(angle);
            double dirZ = Math.cos(angle);
            int i = count++;
            x[i] = lastX + moveX * along + dirX * radius;
            y[i] = lastY + moveY * along;
            z[i] = lastZ + moveZ * along + dirZ * radius;
            velocityX[i] = dirX * side + driftX * 0.5;
            velocityY[i] = speed + driftY * 0.5;
            velocityZ[i] = dirZ * side + driftZ * 0.5;
            age[i] = (float) ((1 - along) * dt);
            life[i] = (float) lifetime;
            size[i] = (float) particleSize;
            rotation[i] = (float) turn;
            spin[i] = (float) turnRate;
            inner[i] = isInner;
        }
        lastTime = time;
        lastX = ex;
        lastY = ey;
        lastZ = ez;
    }

    private void remove(int i) {
        int last = --count;
        x[i] = x[last];
        y[i] = y[last];
        z[i] = z[last];
        velocityX[i] = velocityX[last];
        velocityY[i] = velocityY[last];
        velocityZ[i] = velocityZ[last];
        age[i] = age[last];
        life[i] = life[last];
        size[i] = size[last];
        rotation[i] = rotation[last];
        spin[i] = spin[last];
        inner[i] = inner[last];
    }

    /**
     * The inner or outer flames as camera-facing quads, relative to the camera; uv spans the fire texture. A glow
     * pass draws the inner flames again with a lower alphaScale and spread &gt; 1.
     */
    public void emit(QuadSink sink, boolean innerFlames, int fire, int core, int ember, float alphaScale,
            float spread, double cameraX, double cameraY, double cameraZ, float[] right, float[] up) {
        int emberMix = Argb.mix(fire, ember, 0.45f);
        int hot = Argb.mix(core, 0xFFFFFFFF, 0.4f);
        int warm = Argb.mix(core, fire, 0.55f);
        for (int i = 0; i < count; i++) {
            if (inner[i] != innerFlames) {
                continue;
            }
            double t = Math.max(0, Math.min(1, age[i] / life[i]));
            double shrink;
            double alpha;
            int color;
            float stretch;
            if (innerFlames) {
                shrink = 1 - 0.65 * t;
                alpha = ease(t, 0.12) * (1 - ease(t - 0.35, 0.65)) * 0.55;
                color = t < 0.45 ? Argb.mix(hot, core, (float) (t / 0.45))
                        : Argb.mix(core, warm, (float) ((t - 0.45) / 0.55));
                stretch = 1.1f;
            } else {
                shrink = t < 0.15 ? 0.55 + 0.45 * t / 0.15 : 1 - 0.7 * (t - 0.15) / 0.85;
                alpha = ease(t, 0.14) * (1 - ease(t - 0.5, 0.5)) * 0.9;
                color = t < 0.5 ? fire : Argb.mix(fire, emberMix, (float) ((t - 0.5) / 0.5));
                stretch = 1.15f;
            }
            int a = (int) Math.round(Math.max(0, Math.min(1, alpha * alphaScale)) * 255);
            if (a == 0) {
                continue;
            }
            int argb = a << 24 | color & 0xFFFFFF;
            float half = (float) (size[i] * shrink) * spread;
            float cos = (float) Math.cos(rotation[i]);
            float sin = (float) Math.sin(rotation[i]);
            float cx = (float) (x[i] - cameraX);
            float cy = (float) (y[i] - cameraY);
            float cz = (float) (z[i] - cameraZ);
            for (int corner = 0; corner < 4; corner++) {
                int sx = corner == 1 || corner == 2 ? 1 : -1;
                int sy = corner < 2 ? -1 : 1;
                float dx = (sx * cos - sy * stretch * sin) * half;
                float dy = (sx * sin + sy * stretch * cos) * half;
                sink.vertex(cx + right[0] * dx + up[0] * dy, cy + right[1] * dx + up[1] * dy,
                        cz + right[2] * dx + up[2] * dy, (sx + 1) / 2f, (sy + 1) / 2f, argb);
            }
        }
    }

    private static double ease(double x, double duration) {
        double t = Math.max(0, Math.min(1, x / duration));
        return t * t * (3 - 2 * t);
    }
}
