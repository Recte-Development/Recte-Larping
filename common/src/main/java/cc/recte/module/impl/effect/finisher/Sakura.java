package cc.recte.module.impl.effect.finisher;

import cc.recte.module.impl.effect.Avatar;
import cc.recte.module.impl.effect.BodyPart;
import cc.recte.module.impl.effect.Colors;
import cc.recte.module.impl.effect.EffectSound;
import cc.recte.module.impl.effect.EffectWorld;
import cc.recte.module.impl.effect.Mesh;

/**
 * The body falls and turns to petals. A shockwave lays petals across the ground, a pillar of light rises, petals
 * swirl into a sphere that bursts, a second wave blows the ground petals away, and the petals settle into a
 * yin-yang seal that fades.
 */
public final class Sakura extends Finisher {
    public static final int PRIMARY = 0xFFFFA6C6;
    public static final int SECONDARY = 0xFFFFF2F7;
    private static final int DEEP_PINK = 0xFFE07A9C;
    /** The seal's dark half, drawn faint so the ground shows through. */
    private static final int SEAL_DARK = 0xFF2A1820;
    /** Radius of the dot in each lobe of the seal, in seal units. */
    private static final double DOT_RADIUS = 0.14;
    private static final int GROUND_PETALS = 220;
    private static final int RISING_PETALS = 100;
    private static final int RING_PETALS = 180;
    private static final int BURST_PETALS = 60;
    private static final int SEAL_PETALS = 430;
    private static final int RIM_PETALS = 70;
    private static final int OUTER_PETALS = 72;
    /** Order of the parts turning to petals: head, body, right arm, left arm, right leg, left leg. */
    private static final int[] DISSOLVE_ORDER = {4, 2, 0, 3, 5, 1};
    private static final float GOLDEN_ANGLE = 2.39996f;

    private final GroundMap ground;

    public Sakura(int victimId, Avatar avatar, long seed, int primary, int secondary) {
        super(victimId, avatar, seed, primary, secondary);
        cue(1f, EffectSound.BEACON_ACTIVATE, 1.4f);
        cue(3.2f, EffectSound.WIND_CHARGE_BURST, 1.1f);
        cue(5f, EffectSound.AMETHYST_CHIME, 0.9f);
        ground = new GroundMap(originX, originY, originZ);
        ground.request(originX, originZ);
        ground.requestDisc(2f);
        for (int i = 0; i < GROUND_PETALS; i++) {
            double distance = groundPetalDistance(i);
            double angle = TWO_PI * random(1100 + i);
            ground.request(originX + distance * Math.cos(angle), originZ + distance * Math.sin(angle));
        }
        ground.requestDisc(4.75f);
    }

    @Override
    public float duration() {
        return 8f;
    }

    @Override
    public EffectSound openingSound() {
        return EffectSound.CHERRY_LEAVES_BREAK;
    }

    @Override
    public void tick(EffectWorld world, float age, boolean sound, float volume) {
        super.tick(world, age, sound, volume);
        ground.tick(world);
    }

    @Override
    void paint(Paint p, float t) {
        float groundY = ground.center();
        double sphereY = groundY + 1.45;
        int light = Colors.lerp(secondary, Colors.WHITE, 0.55f);
        drawBody(p, t, groundY);

        p.glow(originX, originY + 0.9, originZ, 0.45f + 1.6f * t,
                Colors.scaleAlpha(light, window(t, 0f, 0.42f) * p.fade));
        if (t >= 0.06f && t < 3.2f) {
            float radius = t < 2.1f
                    ? 13f * (1f - (float) Math.pow(1f - Math.min((t - 0.06f) / 1.5f, 1f), 3))
                    : 13f * (1f - square((t - 2.1f) / 1.1f));
            float strength;
            if (t < 1.6f) {
                strength = 1f - 0.55f * smooth((t - 0.06f) / 1.5f);
            } else if (t < 2.1f) {
                strength = 0.45f + 0.08f * (float) Math.sin(4f * (t - 1.6f));
            } else {
                strength = 0.45f + 0.55f * smooth((t - 2.1f) / 1.1f);
            }
            shockwave(p, groundY, radius, strength * p.fade, 0.95f, light);
        }
        pillar(p, t, groundY, light);
        sphere(p, t, sphereY, light);
        rays(p, t, sphereY, light);
        afterBurst(p, t, groundY, sphereY, light);
        float sealGlow = smooth(t - 4.3f) * (1f - smooth((t - 5.4f) / 0.6f));
        p.disc(originX, groundY + 0.05, originZ, 0.7f + 0.35f * sealGlow, Colors.scaleAlpha(light, 0.8f * sealGlow * p.fade));
        float seal = smooth((t - 5f) / 0.8f) * (1f - smooth((t - 6.9f) / 1.1f));
        float sealRadius = sealRadius(t);
        p.ring(originX, groundY + 0.05, originZ, sealRadius, 0.3f, Colors.scaleAlpha(light, 0.55f * seal * p.fade));
        p.disc(originX, groundY + 0.045, originZ, 1.05f * sealRadius, Colors.scaleAlpha(light, 0.14f * seal * p.fade));

        groundPetals(p, t);
        swirlPetals(p, t, groundY, sphereY);
        if (t >= 5f) {
            sealPetals(p, t, groundY, sealRadius);
        }
    }

    /** The body tips over onto its left side, settles to the ground and turns to petals part by part. */
    private void drawBody(Paint p, float t, float groundY) {
        float fall = Math.min(1f, (float) Math.sqrt(1.6f * t)) * HALF_PI;
        float cos = (float) Math.cos(fall);
        float sin = (float) Math.sin(fall);
        double base = originY + (groundY - originY) * smooth(t / 0.45f);
        for (BodyPart part : BodyPart.values()) {
            int i = part.ordinal();
            float across = lateral[i] * cos + (float) restY[i] * sin;
            float up = -lateral[i] * sin + (float) restY[i] * cos + 0.24f * sin;
            float dissolve = smooth((t - 0.4f - 0.025f * DISSOLVE_ORDER[i]) / 0.28f);
            part(p, part, originX + across * Math.cos(yaw), base + up, originZ + across * Math.sin(yaw),
                    0f, 0f, fall, 1f, 1f, dissolve);
        }
    }

    private void shockwave(Paint p, float groundY, float radius, float strength, float height, int light) {
        p.ring(originX, groundY + 0.06, originZ, radius, 0.6f + 0.06f * radius, Colors.scaleAlpha(light, 0.85f * strength));
        p.wall(originX, groundY, originZ, radius, height, Colors.scaleAlpha(light, 0.6f * strength));
    }

    /** A column of light from 1 to 6 s, swelling while the sphere bursts. */
    private void pillar(Paint p, float t, float groundY, int light) {
        if (t < 1f || t > 6.5f) {
            return;
        }
        float alpha = smooth((t - 1f) / 0.35f) * (1f - smooth(t - 5f)) * p.fade * (0.93f + 0.07f * (float) Math.sin(9f * t));
        float height = 44f * smooth((t - 1f) / 0.5f);
        float boost = 1f + 0.45f * window(t, 3.2f, 3.9f);
        float width = (0.16f + 0.1f * (1f - smooth(t - 5f))) * boost;
        float[] widths = {8f, 4.5f, 2.2f, 1f};
        float[] alphas = {0.035f, 0.09f, 0.3f, 1f};
        int[] colors = {Colors.lerp(light, primary, 0.35f), light, light, Colors.WHITE};
        double bottom = groundY - 0.1;
        double knee = groundY + Math.min(height, 3.5f);
        for (int layer = 0; layer < 4; layer++) {
            float w = width * widths[layer];
            float a = alpha * alphas[layer];
            p.rib(originX, bottom, originZ, originX, knee, originZ, w, w,
                    Colors.scaleAlpha(colors[layer], a), Colors.scaleAlpha(colors[layer], 0.9f * a));
            p.rib(originX, knee, originZ, originX, groundY + height, originZ, w, w,
                    Colors.scaleAlpha(colors[layer], 0.9f * a), colors[layer] & 0x00FFFFFF);
        }
        p.glow(originX, groundY + 0.08, originZ, 0.7f * boost, Colors.scaleAlpha(light, 0.55f * alpha));
    }

    private float sphereRadius(float t) {
        float squeeze = smooth((t - 2.65f) / 0.55f);
        return 1.15f * (0.5f + 0.5f * smooth((t - 0.45f) / 1.05f)) * (1f - 0.24f * squeeze);
    }

    private void sphere(Paint p, float t, double sphereY, int light) {
        if (t < 0.6f || t > 3.4f) {
            return;
        }
        float alpha = smooth((t - 0.6f) / 0.8f) * (1f - smooth((t - 3.2f) / 0.15f)) * p.fade;
        float squeeze = smooth((t - 2.65f) / 0.55f);
        float radius = sphereRadius(t);
        p.glow(originX, sphereY, originZ, 1.7f * radius, Colors.scaleAlpha(primary, alpha * (0.2f + 0.15f * squeeze)));
        p.glow(originX, sphereY, originZ, 0.4f + 0.25f * squeeze,
                Colors.scaleAlpha(Colors.WHITE, alpha * (0.35f + 0.45f * squeeze)));
    }

    private void rays(Paint p, float t, double sphereY, int light) {
        if (t < 1.3f || t > 3.2f) {
            return;
        }
        float alpha = smooth((t - 1.3f) / 0.6f) * (1f - smooth((t - 2.9f) / 0.3f)) * p.fade;
        for (int i = 0; i < 10; i++) {
            double azimuth = TWO_PI * random(1500 + i) + 0.15 * t;
            double elevation = -0.15 + 0.75 * random(1510 + i);
            double length = 4 + 3 * random(1520 + i);
            double dx = Math.cos(azimuth) * Math.cos(elevation) * length;
            double dy = Math.sin(elevation) * length;
            double dz = Math.sin(azimuth) * Math.cos(elevation) * length;
            float shimmer = 0.6f + 0.4f * (float) Math.sin(1.7f * t + 2.1f * i);
            p.rib(originX, sphereY, originZ, originX + dx, sphereY + dy, originZ + dz, 0.05f, 0.45f,
                    Colors.scaleAlpha(light, 0.3f * alpha * shimmer), light & 0x00FFFFFF);
        }
    }

    /** The sphere bursts at 3.2 s: a flash, streaks along the ground and a second, larger wave. */
    private void afterBurst(Paint p, float t, float groundY, double sphereY, int light) {
        float tau = t - 3.2f;
        if (tau < 0f) {
            return;
        }
        float flash = window(tau, 0f, 0.55f) * p.fade;
        p.glow(originX, sphereY, originZ, 1.1f + 2.4f * tau, Colors.scaleAlpha(Colors.WHITE, flash));
        p.glow(originX, groundY + 0.1, originZ, 1.6f + 3f * tau, Colors.scaleAlpha(light, 0.8f * flash));
        float streak = 0.7f * window(tau, 0f, 0.85f) * p.fade;
        if (streak > 0f) {
            for (int i = 0; i < 18; i++) {
                double azimuth = (i + 0.5 * random(1600 + i)) * TWO_PI / 18;
                double elevation = 0.05 + 0.85 * random(1620 + i);
                double length = (5 + 4 * random(1640 + i)) * smooth(tau / 0.18f);
                p.rib(originX, groundY + 0.15, originZ,
                        originX + Math.cos(azimuth) * Math.cos(elevation) * length,
                        groundY + 0.15 + Math.sin(elevation) * length,
                        originZ + Math.sin(azimuth) * Math.cos(elevation) * length,
                        0.14f, 0.03f, Colors.scaleAlpha(Colors.WHITE, streak), light & 0x00FFFFFF);
            }
        }
        float wave = tau - 0.02f;
        if (wave >= 0f && wave <= 1.4f) {
            float radius = 16f * (1f - (float) Math.pow(1f - Math.min(wave / 1.3f, 1f), 3));
            float strength = (float) Math.pow(1f - wave / 1.4f, 1.5) * p.fade;
            shockwave(p, groundY, radius, strength, 0.95f * (1f - wave / 2.8f), light);
        }
    }

    private float sealRadius(float t) {
        float grow = Math.max(0f, Math.min(1f, t - 5f));
        return 2.9f * (0.25f + 0.75f * (1f - (float) Math.pow(1f - grow, 3)));
    }

    private double groundPetalDistance(int i) {
        return Math.sqrt(1.6 + 110.76 * random(1000 + i));
    }

    /** Petals laid by the first wave where it passes, and blown away by the second. */
    private void groundPetals(Paint p, float t) {
        for (int i = 0; i < GROUND_PETALS; i++) {
            double distance = groundPetalDistance(i);
            float arrive = 0.06f + 1.5f * (1f - (float) Math.cbrt(1 - Math.min(distance / 13, 0.999)));
            float settled = smooth((t - arrive) / 0.3f);
            if (settled <= 0f) {
                continue;
            }
            float leave = 3.22f + 1.3f * (1f - (float) Math.cbrt(1 - distance / 16));
            float blown = smooth((t - leave) / 0.4f);
            if (blown >= 1f) {
                continue;
            }
            float angle = TWO_PI * random(1100 + i);
            float h = ground.at(originX + distance * Math.cos(angle), originZ + distance * Math.sin(angle));
            if (Float.isNaN(h)) {
                continue;
            }
            double reach = distance - 0.7 * (1 - settled) + 1.1 * blown;
            double y = h + 0.03 + 0.0003 * i + 0.4 * (1 - settled) + 0.6 * blown;
            float tilt = 0.9f * (1f - settled) + 1.4f * blown + 0.08f * (float) Math.sin(3 * angle);
            float turn = angle + 2f * blown;
            float size = (0.28f + 0.18f * random(1200 + i)) * (float) Math.sqrt(settled);
            float shade = random(1300 + i);
            int color = Colors.lerp(Colors.lerp(primary, DEEP_PINK, 0.3f * shade), secondary, Math.max(0f, shade - 0.55f));
            petal(p, originX + reach * Math.cos(angle), y + 0.5 * Math.sin(tilt) * size,
                    originZ + reach * Math.sin(angle), turn, tilt, size, 0.74f * size,
                    Colors.scaleAlpha(color, 0.97f * (1f - blown)));
        }
    }

    /**
     * Petals rising from the body and from a ring on the ground, orbiting the sphere on their own great circles,
     * then thrown out by the burst and spiralling back down to settle.
     */
    private void swirlPetals(Paint p, float t, float groundY, double sphereY) {
        int total = RISING_PETALS + RING_PETALS + BURST_PETALS;
        float radius = sphereRadius(Math.min(t, 3.2f));
        for (int i = 0; i < total; i++) {
            long n = 2000 + i * 16L;
            boolean burstOnly = i >= RISING_PETALS + RING_PETALS;
            float launch = i < RISING_PETALS ? 0.4f + 0.45f * random(n) : 0.75f + 0.75f * random(n);
            if (burstOnly ? t < 3.2f : t < launch) {
                continue;
            }
            // A great circle around the sphere's center, turning with the whole sphere.
            float tiltA = TWO_PI * random(n + 1);
            float tiltB = (float) Math.acos(2 * random(n + 2) - 1);
            float speed = (1f + 0.9f * random(n + 3)) * (random(n + 4) < 0.5f ? -1f : 1f);
            float orbit = radius * (0.82f + 0.26f * random(n + 5));
            float clock = Math.min(t, 3.2f);
            float phase = TWO_PI * random(n + 6) + speed * clock;
            double ux = Math.cos(phase);
            double uy = Math.sin(phase) * Math.sin(tiltB);
            double uz = Math.sin(phase) * Math.cos(tiltB);
            double spin = tiltA + 0.55 * clock;
            double ox = (ux * Math.cos(spin) - uz * Math.sin(spin)) * orbit;
            double oz = (ux * Math.sin(spin) + uz * Math.cos(spin)) * orbit;
            double x = originX + ox;
            double y = sphereY + uy * orbit;
            double z = originZ + oz;
            if (!burstOnly && t < launch + 0.55f) {
                float s = smooth((t - launch) / 0.55f);
                double startX;
                double startY;
                double startZ;
                if (i < RISING_PETALS) {
                    double along = 0.1 + 1.6 * random(n + 7);
                    double side = (random(n + 8) - 0.5) * 0.3;
                    startX = originX + Math.cos(yaw) * along - Math.sin(yaw) * side;
                    startY = groundY + 0.2 + 0.15 * random(n + 9);
                    startZ = originZ + Math.sin(yaw) * along + Math.cos(yaw) * side;
                } else {
                    double ringRadius = 0.4 + 1.6 * random(n + 7);
                    double ringAngle = TWO_PI * random(n + 8);
                    startX = originX + Math.cos(ringAngle) * ringRadius;
                    startY = groundY + 0.04;
                    startZ = originZ + Math.sin(ringAngle) * ringRadius;
                }
                x = startX + (x - startX) * s;
                y = startY + (y - startY) * s + 0.35 * Math.sin(Math.PI * s);
                z = startZ + (z - startZ) * s;
            }
            float alpha = 1f;
            float flatness = 0f;
            float tau = t - 3.2f;
            if (tau > 0f) {
                float out = 1f - (float) Math.exp(-5f * tau);
                float settle = 1.3f + random(n + 10);
                float home = smooth(tau / settle);
                double angle = Math.atan2(z - originZ, x - originX) + (1.5 + 1.5 * random(n + 11)) * tau;
                double startRadius = Math.hypot(x - originX, z - originZ);
                double flung = startRadius + (1.6 + 3.4 * random(n + 12) - startRadius) * out;
                double rest = 0.2 + 0.7 * random(n + 13);
                double r = flung + (rest - flung) * home;
                double flungY = y + (0.5 + 2.4 * random(n + 14)) * out;
                y = flungY + (groundY + 0.04 - flungY) * home;
                x = originX + Math.cos(angle) * r;
                z = originZ + Math.sin(angle) * r;
                alpha = 1f - smooth((tau - settle) / 0.5f);
                flatness = home;
            }
            if (alpha <= 0f) {
                continue;
            }
            float grow = burstOnly ? Math.min(1f, 6f * (t - 3.2f)) : Math.min(1f, 0.55f + 1.6f * (t - launch));
            float size = (burstOnly ? 0.065f : 0.12f) * grow;
            float tumble = (1.4f + 2.2f * random(n + 15)) * t;
            float tilt = tumble * (1f - flatness);
            int color = burstOnly ? Colors.WHITE : Colors.lerp(primary, secondary, 0.7f * random(n + 16));
            petal(p, x, y, z, TWO_PI * random(n + 17) + 0.5f * tumble, tilt, 1.15f * size, 0.85f * size,
                    Colors.scaleAlpha(color, alpha));
        }
    }

    /**
     * The yin-yang seal: a disc of petals in a light and a dark half, each with a dot of the other, inside a rim of
     * light petals and a scatter of colored ones. It grows out from the center, turns slowly and drifts away.
     */
    private void sealPetals(Paint p, float t, float groundY, float sealRadius) {
        float scale = Math.max(0.6f, sealRadius / 2.9f);
        float turn = yaw + 0.3f * (t - 5f);
        float cos = (float) Math.cos(turn);
        float sin = (float) Math.sin(turn);
        int pale = Colors.lerp(secondary, Colors.WHITE, 0.7f);
        int count = SEAL_PETALS + RIM_PETALS + OUTER_PETALS;
        for (int k = 0; k < count; k++) {
            long n = 9000 + k * 8L;
            float r;
            float angle;
            float size;
            float lift = 0f;
            float tilt = 0f;
            float delay = random(n + 6);
            float spin = TWO_PI * random(n + 7);
            // 0 light seal, 1 dark seal, 2 rim, 3 scattered: each kind lies a little above the one before.
            int kind;
            if (k < SEAL_PETALS) {
                r = 0.965f * (float) Math.sqrt((k + 0.5f) / SEAL_PETALS);
                angle = k * GOLDEN_ANGLE;
                size = k == 0 ? 0.2f : 0.2f + 0.05f * random(n);
                kind = isLight(r * Math.cos(angle), r * Math.sin(angle)) ? 0 : 1;
            } else if (k < SEAL_PETALS + RIM_PETALS) {
                r = 0.975f + 0.065f * random(n);
                angle = TWO_PI * (k - SEAL_PETALS + 0.3f * random(n + 1)) / RIM_PETALS;
                size = 0.17f + 0.03f * random(n + 2);
                kind = 2;
            } else {
                r = 1.05f + 0.45f * (float) Math.sqrt(random(n));
                angle = TWO_PI * random(n + 1);
                size = 0.2f + 0.1f * random(n + 2);
                lift = 0.22f * square(random(n + 3));
                tilt = 0.6f * random(n + 4);
                kind = 3;
            }
            float appear = smooth((t - 5f - 0.5f * Math.min(r, 1.2f) - 0.08f * delay) / 0.35f);
            if (appear <= 0f) {
                continue;
            }
            float leave = smooth((t - 6.9f - 0.3f * delay) / 0.8f);
            if (leave >= 1f) {
                continue;
            }
            float across = r * sealRadius * (float) Math.cos(angle);
            float along = r * sealRadius * (float) Math.sin(angle);
            // Leaving petals drift half a block outward, however far out they started.
            float push = 1f + 0.5f * leave / Math.max(0.3f, r * sealRadius);
            double x = originX + (across * cos - along * sin) * push;
            double z = originZ + (across * sin + along * cos) * push;
            float h = ground.at(x, z);
            double y = (Float.isNaN(h) ? groundY : h) + 0.035 + 0.004 * kind + 0.0006 * (k % 7) + lift * appear
                    + 0.35 * leave + (kind == 3 ? 0.025 * Math.sin(2 * t + 4 * spin) * appear : 0);
            float alpha = (1f - leave) * appear;
            int color;
            if (kind == 1) {
                color = Colors.scaleAlpha(SEAL_DARK, 0.28f * alpha);
            } else if (kind == 3) {
                color = Colors.scaleAlpha(Colors.lerp(primary, secondary, 0.5f * delay), alpha);
            } else {
                color = Colors.scaleAlpha(pale, alpha);
            }
            float petalSize = size * scale * (float) Math.sqrt(appear);
            petal(p, x, y, z, spin + turn, tilt + 0.8f * leave, petalSize, 0.74f * petalSize, color);
        }
    }

    /**
     * Where the seal is light, in its own units: the half with positive x and the lobe of radius 0.5 around
     * (0, -0.5) are light, the rest dark, and each lobe holds a dot of the other shade.
     */
    private static boolean isLight(double x, double y) {
        double upper = x * x + (y - 0.5) * (y - 0.5);
        double lower = x * x + (y + 0.5) * (y + 0.5);
        if (upper <= DOT_RADIUS * DOT_RADIUS) {
            return true;
        }
        if (lower <= DOT_RADIUS * DOT_RADIUS) {
            return false;
        }
        if (upper <= 0.25) {
            return false;
        }
        return lower <= 0.25 || x > 0;
    }

    /**
     * A petal pointing along {@code turn}, tipped up by {@code tilt}, drawn over the scene. The petal sprite
     * runs along its v axis, so the length goes on the second half-axis.
     */
    private static void petal(Paint p, double x, double y, double z, float turn, float tilt,
                              float halfLength, float halfWidth, int argb) {
        float cos = (float) Math.cos(turn);
        float sin = (float) Math.sin(turn);
        float lean = (float) Math.cos(tilt);
        p.petal(Mesh.Layer.ALPHA, x, y, z, -sin * halfWidth, 0f, cos * halfWidth,
                cos * lean * halfLength, (float) Math.sin(tilt) * halfLength, sin * lean * halfLength, argb);
    }

    private static float square(float x) {
        return x * x;
    }
}
