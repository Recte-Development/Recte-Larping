package cc.recte.module.impl.effect.finisher;

import cc.recte.module.impl.effect.Avatar;
import cc.recte.module.impl.effect.BodyPart;
import cc.recte.module.impl.effect.Colors;
import cc.recte.module.impl.effect.EffectSound;

/** The body is pulled apart into a spinning vortex that collapses to a point, flashes, and bursts as a ring. */
public final class Singularity extends Finisher {
    public static final int PRIMARY = 0xFFB180FF;
    public static final int SECONDARY = 0xFF80E9FF;

    public Singularity(int victimId, Avatar avatar, long seed, int primary, int secondary) {
        super(victimId, avatar, seed, primary, secondary);
        cue(1.9f, EffectSound.RESPAWN_ANCHOR_DEPLETE, 1.25f);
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
    void paint(Paint p, float t) {
        float pull = smooth((t - 0.45f) / 1.45f);
        if (pull < 1f) {
            float turn = 8.5f * pull;
            float cos = (float) Math.cos(turn);
            float sin = (float) Math.sin(turn);
            double centerY = originY + 1.05 + 0.35 * Math.sin(Math.PI * pull);
            for (BodyPart part : BodyPart.values()) {
                int i = part.ordinal();
                double dx = restX[i] * (1f - pull);
                double dy = (restY[i] - 1.05) * (1f - pull);
                double dz = restZ[i] * (1f - pull);
                part(p, part, originX + dx * cos + dz * sin, centerY + dy, originZ - dx * sin + dz * cos,
                        2f * pull, turn, 1.2f * pull, 1f - pull, 1f - pull, 0f);
            }
        }

        double cx = originX;
        double cy = originY + 1.15;
        double cz = originZ;
        float alpha = window(t, 0f, 2.05f) * p.fade;
        float collapse = smooth((t - 1.45f) / 0.45f);
        if (alpha > 0f) {
            for (int arm = 0; arm < 3; arm++) {
                double lastX = 0;
                double lastY = 0;
                double lastZ = 0;
                float lastAlpha = 0f;
                for (int j = 0; j <= 56; j++) {
                    float u = j / 56f;
                    double angle = 5 * Math.PI * u - 5 * t + TWO_PI * arm / 3f;
                    double r = (1.45 * (1 - u) + 0.08) * (1 - collapse);
                    double x = cx + r * Math.cos(angle);
                    double y = cy + 1.4 * (u - 0.5) * (1 - collapse);
                    double z = cz + r * Math.sin(angle);
                    float a = alpha * (float) Math.sin(Math.PI * u);
                    if (j > 0) {
                        p.beam(lastX, lastY, lastZ, x, y, z, 0.032f, 0.032f, lastAlpha, a);
                    }
                    lastX = x;
                    lastY = y;
                    lastZ = z;
                    lastAlpha = a;
                }
            }
            p.ring(originX, originY + 0.04, originZ, 1.3f * (1f - collapse), 0.05f, Colors.scaleAlpha(primary, alpha));
            for (int i = 0; i < 48; i++) {
                float fall = fract(0.75f * t + random(i));
                double angle = TWO_PI * random(i + 70) + 3 * t;
                float r = 2.2f * (1f - fall);
                p.spark(cx + r * Math.cos(angle), cy + r * (random(i + 140) - 0.5f), cz + r * Math.sin(angle),
                        0.025f + 0.035f * fall, (float) angle,
                        Colors.scaleAlpha(Colors.lerp(primary, secondary, fall),
                                alpha * (float) Math.sin(Math.PI * fall)));
            }
        }
        float flash = window(t, 1.83f, 2.3f) * p.fade;
        if (flash > 0f) {
            p.spark(cx, cy, cz, 0.2f + 0.5f * flash, t, Colors.scaleAlpha(secondary, flash));
            p.ring(cx, cy, cz, 4f * Math.max(0f, t - 1.85f), 0.065f, Colors.scaleAlpha(secondary, flash));
        }
        burst(p, t - 1.9f, cx, cy, cz, 56, 2.4f);
    }

    private static float fract(float x) {
        return x - (float) Math.floor(x);
    }
}
