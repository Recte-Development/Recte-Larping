package cc.recte.module.impl.effect.finisher;

import cc.recte.module.impl.effect.Avatar;
import cc.recte.module.impl.effect.BodyPart;
import cc.recte.module.impl.effect.Colors;
import cc.recte.module.impl.effect.EffectSound;
import cc.recte.module.impl.effect.EffectWorld;

/**
 * The body rises inside a double helix while three slashes cut across it, then bursts apart; the parts fall
 * and come to rest on the ground.
 */
public final class Execution extends Finisher {
    public static final int PRIMARY = 0xFF65DCFF;
    public static final int SECONDARY = 0xFFFF80DD;
    private static final float RELEASE = 1.25f;

    private final Pieces pieces = new Pieces();

    public Execution(int victimId, Avatar avatar, long seed, int primary, int secondary) {
        super(victimId, avatar, seed, primary, secondary);
        cue(0.85f, EffectSound.TRIDENT_THUNDER, 1.25f);
    }

    @Override
    public float duration() {
        return 4.6f;
    }

    @Override
    public EffectSound openingSound() {
        return EffectSound.AMETHYST_RESONATE;
    }

    @Override
    public void tick(EffectWorld world, float age, boolean sound, float volume) {
        super.tick(world, age, sound, volume);
        if (pieces.released) {
            pieces.tick(world);
        } else if (age >= RELEASE) {
            for (int i = 0; i < 6; i++) {
                float angle = i * (float) Math.PI / 3f + 0.6f * random(i);
                float speed = 1.1f + random(i + 8);
                pieces.release(i, originX + restX[i], originY + restY[i] + 1.7, originZ + restZ[i],
                        (float) Math.cos(angle) * speed, 0.65f + random(i + 15), (float) Math.sin(angle) * speed,
                        2.8f + 2f * random(i + 22));
            }
        }
    }

    @Override
    void paint(Paint p, float t) {
        float alpha = smooth((4.6f - t) / 0.75f);
        float bend = smooth(t / 0.8f);
        for (BodyPart part : BodyPart.values()) {
            int i = part.ordinal();
            float arm = part == BodyPart.RIGHT_ARM ? -1f : part == BodyPart.LEFT_ARM ? 1f : 0f;
            boolean torso = part == BodyPart.HEAD || part == BodyPart.BODY;
            if (!pieces.released) {
                double lift = 1.7 * smooth(t / 0.85f);
                part(p, part, originX + restX[i], originY + restY[i] + lift, originZ + restZ[i],
                        torso ? -0.07f * bend : 0f, 0f, 0.32f * arm * bend, 1f, alpha, 0f);
                continue;
            }
            double x = pieces.x(i, p.partial);
            double y = pieces.y(i, p.partial);
            double z = pieces.z(i, p.partial);
            float spin = pieces.spin(i, p.partial);
            if (pieces.landed[i]) {
                part(p, part, x, y, z, HALF_PI, 0f, 0.45f * spin, 1f, alpha, 0f);
                p.spark(x, y + 0.01, z, 0.11f, 0f, Colors.scaleAlpha(primary, 0.6f * alpha * p.fade));
            } else {
                part(p, part, x, y, z, 0.75f * spin - (torso ? 0.07f : 0f), 0.45f * spin, spin + 0.32f * arm,
                        1f, alpha, 0f);
            }
        }

        float rise = 1.7f * smooth(t / 0.85f);
        float opening = window(t, 0f, 1.4f) * p.fade;
        p.ring(originX, originY + 0.035, originZ, 0.65f + 0.35f * smooth(t / 0.8f), 0.035f,
                Colors.scaleAlpha(primary, opening));
        p.ring(originX, originY + 0.04, originZ, 1.08f, 0.012f, Colors.scaleAlpha(secondary, 0.6f * opening));
        if (opening > 0f) {
            for (int strand = 0; strand < 2; strand++) {
                helixStrand(p, t, strand, rise, opening);
            }
        }
        for (int k = 0; k < 3; k++) {
            slash(p, k, t - (0.82f + 0.14f * k));
        }
        float sinceRelease = t - RELEASE;
        burst(p, sinceRelease, originX, originY + 2.65, originZ, 48, 1.7f);
        p.ring(originX, originY + 0.035, originZ, 0.2f + 2.6f * Math.max(0f, sinceRelease), 0.07f,
                Colors.scaleAlpha(secondary, window(sinceRelease, 0f, 0.75f) * p.fade));
    }

    private void helixStrand(Paint p, float t, int strand, float rise, float alpha) {
        double lastX = 0;
        double lastY = 0;
        double lastZ = 0;
        float lastAlpha = 0f;
        for (int j = 0; j <= 40; j++) {
            float u = j / 40f;
            double angle = 3 * Math.PI * u + 4 * t + strand * Math.PI;
            double x = originX + 0.64 * Math.cos(angle);
            double y = originY + rise + 1.95 * u;
            double z = originZ + 0.64 * Math.sin(angle);
            float a = alpha * (float) Math.sin(Math.PI * u);
            if (j > 0) {
                p.beam(lastX, lastY, lastZ, x, y, z, 0.022f, 0.022f, lastAlpha, a);
            }
            lastX = x;
            lastY = y;
            lastZ = z;
            lastAlpha = a;
        }
    }

    /** A blade arc sweeping through a tilted plane above the body, {@code tau} seconds after it started. */
    private void slash(Paint p, int k, float tau) {
        float alpha = window(tau, 0f, 0.55f) * p.fade;
        if (alpha <= 0f) {
            return;
        }
        double centerY = originY + 2.25 + 0.55 * k;
        float tilt = k == 1 ? -0.3f : 0.3f;
        float sweep = 0.5f * Math.min(tau / 0.12f, 1f);
        double lastX = 0;
        double lastY = 0;
        double lastZ = 0;
        float lastWidth = 0f;
        for (int m = 0; m <= 28; m++) {
            float u = m / 28f;
            double phi = -2.7 + 4.6 * u + sweep;
            double x = originX + 1.1 * Math.cos(phi);
            double y = centerY + tilt * Math.sin(phi);
            double z = originZ + 1.1 * Math.sin(phi);
            float width = 0.085f * (float) Math.sin(Math.PI * u);
            if (m > 0) {
                p.beam(lastX, lastY, lastZ, x, y, z, lastWidth, width, alpha, alpha);
            }
            lastX = x;
            lastY = y;
            lastZ = z;
            lastWidth = width;
        }
        p.ring(originX, centerY, originZ, 0.45f + 2f * tau, 0.028f, Colors.scaleAlpha(secondary, 0.55f * alpha));
    }
}
