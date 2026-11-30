package cc.recte.module.impl.effect.finisher;

import cc.recte.module.impl.effect.Avatar;
import cc.recte.module.impl.effect.BodyPart;
import cc.recte.module.impl.effect.Colors;
import cc.recte.module.impl.effect.EffectSound;

/** The body burns away from the head down inside spiralling flames, shedding embers, until a ring of light. */
public final class SoulPyre extends Finisher {
    public static final int PRIMARY = 0xFFFFB34F;
    public static final int SECONDARY = 0xFF77F4EF;

    public SoulPyre(int victimId, Avatar avatar, long seed, int primary, int secondary) {
        super(victimId, avatar, seed, primary, secondary);
        cue(1.25f, EffectSound.BEACON_DEACTIVATE, 1.25f);
    }

    @Override
    public float duration() {
        return 4.6f;
    }

    @Override
    public EffectSound openingSound() {
        return EffectSound.FIRE_CHARGE;
    }

    @Override
    void paint(Paint p, float t) {
        for (BodyPart part : BodyPart.values()) {
            int i = part.ordinal();
            float burn = smooth((t - 0.35f - 0.3f * (1.8f - (float) restY[i])) / 1.2f);
            part(p, part, originX + restX[i] + 0.04 * burn * Math.sin(2 * t + i), originY + restY[i] + 0.38 * burn,
                    originZ + restZ[i], 0.1f * burn, 0f, 0f, 1f, 1f - 0.2f * burn, burn);
        }

        float alpha = window(t, 0f, 2.9f) * p.fade;
        p.ring(originX, originY + 0.04, originZ, 0.65f + 0.06f * (float) Math.sin(3 * t), 0.045f,
                Colors.scaleAlpha(primary, alpha));
        if (alpha > 0f) {
            for (int k = 0; k < 3; k++) {
                double lastX = 0;
                double lastY = 0;
                double lastZ = 0;
                float lastAlpha = 0f;
                float lastWidth = 0f;
                for (int j = 0; j <= 36; j++) {
                    float u = j / 36f;
                    double angle = 5 * u + 2 * t + TWO_PI * k / 3f;
                    double r = 0.45 * (1 - u) + 0.05;
                    double x = originX + r * Math.cos(angle);
                    double y = originY + 0.2 + 3.4 * u;
                    double z = originZ + r * Math.sin(angle);
                    float a = alpha * (float) Math.sin(Math.PI * u);
                    float width = 0.04f * (1f - u);
                    if (j > 0) {
                        p.beam(lastX, lastY, lastZ, x, y, z, lastWidth, width, lastAlpha, a);
                    }
                    lastX = x;
                    lastY = y;
                    lastZ = z;
                    lastAlpha = a;
                    lastWidth = width;
                }
            }
        }
        for (int i = 0; i < 88; i++) {
            float tau = t - (0.3f + 1.5f * random(i));
            if (tau < 0f || tau > 2f) {
                continue;
            }
            float a = window(tau, 0f, 2f) * p.fade;
            double angle = TWO_PI * random(i + 100) + 1.4 * tau;
            double r = (0.12 + 0.5 * random(i + 200)) * (1 - tau / 2);
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            double x = originX + r * cos;
            double y = originY + 1.8 * random(i + 300) + 1.65 * tau;
            double z = originZ + r * sin;
            p.beam(x - 0.02 * cos, y - 0.1 - 0.03 * tau, z - 0.02 * sin, x, y, z, 0.025f, 0.025f, a, a);
            p.spark(x, y, z, 0.035f, (float) angle, Colors.scaleAlpha(Colors.lerp(primary, secondary, tau / 2f), a));
        }
        p.ring(originX, originY + 0.05, originZ, 1.9f * Math.max(0f, t - 1.55f), 0.045f,
                Colors.scaleAlpha(secondary, window(t, 1.55f, 2.5f) * p.fade));
    }
}
