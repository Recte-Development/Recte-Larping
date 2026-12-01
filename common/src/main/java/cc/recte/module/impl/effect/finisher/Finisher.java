package cc.recte.module.impl.effect.finisher;

import cc.recte.module.impl.effect.Avatar;
import cc.recte.module.impl.effect.BodyPart;
import cc.recte.module.impl.effect.Colors;
import cc.recte.module.impl.effect.EffectFrame;
import cc.recte.module.impl.effect.EffectSound;
import cc.recte.module.impl.effect.EffectWorld;
import cc.recte.module.impl.effect.Easing;
import cc.recte.module.impl.effect.Mesh;
import cc.recte.module.impl.effect.Sprite;

import java.util.ArrayList;
import java.util.List;

/**
 * One kill finisher playing where a victim died. Times are seconds since the kill; positions are world
 * coordinates around {@link #originX}, the victim's feet at death.
 */
public abstract class Finisher {
    /** Seconds a retired finisher takes to fade out. */
    public static final float RETIRE_SECONDS = 0.45f;
    static final float TWO_PI = (float) (Math.PI * 2);
    static final float HALF_PI = (float) (Math.PI / 2);
    private static final int EMBER = 0xFFFFEDB8;

    public final int victimId;
    final Avatar avatar;
    final double originX, originY, originZ;
    /** The victim's body yaw at death, radians. */
    final float yaw;
    final long seed;
    final int primary;
    final int secondary;
    /** Each part's rest offset from the feet, turned by the body yaw. */
    final double[] restX = new double[6];
    final double[] restY = new double[6];
    final double[] restZ = new double[6];
    /** Each part's box center across the body, in blocks: positive is the victim's left. */
    final float[] lateral = new float[6];

    private final List<Cue> cues = new ArrayList<Cue>();
    private int nextCue;
    private float retiredAt = -1f;

    Finisher(int victimId, Avatar avatar, long seed, int primary, int secondary) {
        this.victimId = victimId;
        this.avatar = avatar;
        this.seed = seed;
        this.primary = primary;
        this.secondary = secondary;
        originX = avatar.x;
        originY = avatar.y;
        originZ = avatar.z;
        yaw = (float) Math.toRadians(avatar.bodyYaw);
        for (BodyPart part : BodyPart.values()) {
            int i = part.ordinal();
            lateral[i] = part.boxX(avatar.slim) / 16f * 0.9375f;
            restX[i] = lateral[i] * Math.cos(yaw);
            restY[i] = (24f - part.boxY) / 16f * 0.9375f;
            restZ[i] = lateral[i] * Math.sin(yaw);
        }
    }

    public abstract float duration();

    /** The sound played when the finisher starts, at pitch 0.8. */
    public abstract EffectSound openingSound();

    void cue(float time, EffectSound sound, float pitch) {
        cues.add(new Cue(time, sound, pitch));
    }

    /** Ticks the finisher at its age at the end of the tick; plays cues that came due unless it is retiring. */
    public void tick(EffectWorld world, float age, boolean sound, float volume) {
        while (nextCue < cues.size() && age >= cues.get(nextCue).time) {
            Cue cue = cues.get(nextCue++);
            if (sound && volume > 0f && !isRetiring()) {
                world.playSound(cue.sound, originX, originY, originZ, volume, cue.pitch);
            }
        }
    }

    /** Draws the finisher at age {@code t}. */
    public final void draw(Paint paint, float t) {
        paint.primary = primary;
        paint.secondary = secondary;
        paint(paint, t);
    }

    abstract void paint(Paint paint, float t);

    public void retire(float now) {
        if (retiredAt < 0f) {
            retiredAt = now;
        }
    }

    public boolean isRetiring() {
        return retiredAt >= 0f;
    }

    /** True once a retired finisher has faded out. */
    public boolean isFaded(float now) {
        return retiredAt >= 0f && now - retiredAt >= RETIRE_SECONDS;
    }

    /** 1 until retired, then fading to 0. */
    public float retireFade(float now) {
        return retiredAt < 0f ? 1f : 1f - Easing.smooth((now - retiredAt) / RETIRE_SECONDS);
    }

    public double distanceSq(double x, double y, double z) {
        double dx = x - originX;
        double dy = y - originY;
        double dz = z - originZ;
        return dx * dx + dy * dy + dz * dz;
    }

    /** A random number in 0..1 fixed per finisher and index (SplitMix64). */
    final float random(long n) {
        long z = seed + n * 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return (float) (((z ^ (z >>> 31)) >>> 11) * 0x1.0p-53);
    }

    static float smooth(float x) {
        return Easing.smooth(x);
    }

    /** Fades in over 0.09 s from {@code from} and out over the 0.22 s before {@code to}; 0 outside. */
    static float window(float t, float from, float to) {
        if (t < from || t >= to) {
            return 0f;
        }
        return smooth((t - from) / 0.09f) * smooth((to - t) / 0.22f);
    }

    /**
     * Sparks bursting out of a point {@code tau} seconds ago: count of them at {@code speed} blocks a second,
     * falling as they fly, each a short beam with a star at its head.
     */
    final void burst(Paint p, float tau, double x, double y, double z, int count, float speed) {
        burst(p, tau, x, y, z, count, speed, 1f);
    }

    /** As {@link #burst(Paint, float, double, double, double, int, float)}, at {@code strength} times the opacity. */
    final void burst(Paint p, float tau, double x, double y, double z, int count, float speed, float strength) {
        burst(p, tau, x, y, z, count, speed, strength, primary, secondary);
    }

    /** As {@link #burst(Paint, float, double, double, double, int, float, float)}, in two colors of its own. */
    final void burst(Paint p, float tau, double x, double y, double z, int count, float speed, float strength,
                     int tail, int head) {
        if (tau < 0f || tau > 1.2f) {
            return;
        }
        float alpha = window(tau, 0f, 1.2f) * p.fade * strength;
        for (int i = 0; i < count; i++) {
            float theta = TWO_PI * random(i + 400);
            float dx = speed * (float) Math.cos(theta);
            float dy = speed * (random(i + 500) - 0.3f);
            float dz = speed * (float) Math.sin(theta);
            double px = x + dx * tau;
            double py = y + dy * tau - 0.9f * tau * tau;
            double pz = z + dz * tau;
            p.beam(px - 0.06f * dx, py - 0.06f * dy, pz - 0.06f * dz, px, py, pz, 0.022f, 0.022f, alpha, alpha,
                    tail, head);
            p.spark(px, py, pz, 0.027f, theta, Colors.scaleAlpha(head, alpha));
        }
    }

    /**
     * The body tipping forward about its feet onto its face, {@code fall} 0 standing to 1 flat with the parts resting
     * on the ground, then burning away by {@code dissolve}.
     */
    final void fallForward(Paint p, float fall, float alpha, float dissolve) {
        float angle = fall * HALF_PI;
        for (BodyPart part : BodyPart.values()) {
            int i = part.ordinal();
            double ahead = restY[i] * Math.sin(angle);
            part(p, part, originX + restX[i] - ahead * Math.sin(yaw),
                    originY + restY[i] * Math.cos(angle) + 0.27 * fall, originZ + restZ[i] + ahead * Math.cos(yaw),
                    -angle, 0f, 0f, 1f, alpha, dissolve);
        }
    }

    /** Draws a body part with its box centered on a point; {@code dissolve} burns it away toward an ember glow. */
    final void part(Paint p, BodyPart part, double x, double y, double z, float rotX, float rotY, float rotZ,
                    float scale, float alpha, float dissolve) {
        if (dissolve >= 1f) {
            return;
        }
        int tint = Colors.WHITE;
        if (dissolve > 0f) {
            int ember = Colors.lerp(Colors.lerp(Colors.WHITE, primary, 0.85f), EMBER, 0.5f);
            tint = Colors.lerp(Colors.WHITE, ember, Math.min(1f, dissolve * 1.6f));
        }
        p.mesh.part(avatar, part, x, y, z, yaw, rotX, rotY, rotZ, scale,
                Colors.scaleAlpha(tint, alpha * (1f - dissolve) * p.fade));
    }

    private static final class Cue {
        final float time;
        final EffectSound sound;
        final float pitch;

        Cue(float time, EffectSound sound, float pitch) {
            this.time = time;
            this.sound = sound;
            this.pitch = pitch;
        }
    }

    /** Draws for one finisher in one frame: the reference's rings, walls, beams, sparks and petals. */
    public static final class Paint {
        public Mesh mesh;
        /** The frame being drawn, for the eye and the screen's axes. */
        public EffectFrame frame;
        /** The retire fade of the finisher being drawn. */
        public float fade;
        public boolean bloom;
        /** How far the frame is between ticks, for parts moved at 20 Hz. */
        public float partial;
        int primary;
        int secondary;

        /** A flat ring: opaque at {@code radius}, 0.22 at half the width out, gone {@code width} away. */
        void ring(double x, double y, double z, float radius, float width, int argb) {
            ring(x, y, z, 1f, 0f, 0f, 0f, 0f, 1f, radius, width, argb);
        }

        /** As {@link #ring(double, double, double, float, float, int)}, in the plane of the unit vectors a and b. */
        void ring(double x, double y, double z, float ax, float ay, float az, float bx, float by, float bz,
                  float radius, float width, int argb) {
            mesh.arc(Mesh.Layer.ADDITIVE, Sprite.RING, x, y, z, ax, ay, az, bx, by, bz, radius, 2f * width,
                    0f, TWO_PI, 64, argb);
        }

        /** A flat disc, the color at its center fading to nothing at the rim. */
        void disc(double x, double y, double z, float radius, int argb) {
            mesh.disc(Mesh.Layer.ADDITIVE, x, y, z, 1f, 0f, 0f, 0f, 0f, 1f, radius, 40, argb);
        }

        /** A ring of light rising from the ground: clear 0.35 below, the color just above, clear at the top. */
        void wall(double x, double y, double z, float radius, float height, int argb) {
            if ((argb >>> 24) == 0 || radius <= 0f) {
                return;
            }
            int clear = argb & 0x00FFFFFF;
            for (int i = 0; i < 72; i++) {
                double a0 = Math.PI * 2 * i / 72;
                double a1 = Math.PI * 2 * (i + 1) / 72;
                double x0 = x + Math.cos(a0) * radius;
                double z0 = z + Math.sin(a0) * radius;
                double x1 = x + Math.cos(a1) * radius;
                double z1 = z + Math.sin(a1) * radius;
                mesh.quad(Mesh.Layer.ADDITIVE, x0, y - 0.35, z0, clear, x1, y - 0.35, z1, clear,
                        x1, y + 0.08, z1, argb, x0, y + 0.08, z0, argb);
                mesh.quad(Mesh.Layer.ADDITIVE, x0, y + 0.08, z0, argb, x1, y + 0.08, z1, argb,
                        x1, y + height, z1, clear, x0, y + height, z0, clear);
            }
        }

        /** A camera-facing strip with a width and color at each end. */
        void rib(double ax, double ay, double az, double bx, double by, double bz,
                 float widthA, float widthB, int argbA, int argbB) {
            mesh.line(Mesh.Layer.ADDITIVE, Sprite.WHITE, ax, ay, az, bx, by, bz, widthA, widthB, argbA, argbB);
        }

        /** An energy beam: a strip blending the two colors, and a white-hot core a third as wide. */
        void beam(double ax, double ay, double az, double bx, double by, double bz,
                  float widthA, float widthB, float alphaA, float alphaB) {
            beam(ax, ay, az, bx, by, bz, widthA, widthB, alphaA, alphaB, primary, secondary);
        }

        /**
         * As {@link #beam(double, double, double, double, double, double, float, float, float, float)}, from one
         * color at the start to another at the end.
         */
        void beam(double ax, double ay, double az, double bx, double by, double bz,
                  float widthA, float widthB, float alphaA, float alphaB, int colorA, int colorB) {
            if (alphaA <= 0.001f && alphaB <= 0.001f) {
                return;
            }
            rib(ax, ay, az, bx, by, bz, widthA, widthB,
                    Colors.scaleAlpha(colorA, 0.5f * alphaA), Colors.scaleAlpha(colorB, 0.5f * alphaB));
            int core = Colors.lerp(colorA, Colors.WHITE, 0.75f);
            rib(ax, ay, az, bx, by, bz, 0.3f * widthA, 0.3f * widthB,
                    Colors.scaleAlpha(core, alphaA), Colors.scaleAlpha(Colors.WHITE, alphaB));
            if (bloom) {
                rib(ax, ay, az, bx, by, bz, 2.5f * widthA, 2.5f * widthB,
                        Colors.scaleAlpha(colorA, 0.12f * alphaA), Colors.scaleAlpha(colorB, 0.12f * alphaB));
            }
        }

        /** A five-pointed star, {@code size} blocks from center to tip. */
        void spark(double x, double y, double z, float size, float rotation, int argb) {
            mesh.sprite(Mesh.Layer.ADDITIVE, Sprite.STAR, x, y, z, size, rotation, argb);
            if (bloom) {
                mesh.sprite(Mesh.Layer.ADDITIVE, Sprite.BLOOM, x, y, z, size * 2.2f, 0f, Colors.scaleAlpha(argb, 0.3f));
            }
        }

        /** A soft glow, {@code size} blocks from center to edge. */
        void glow(double x, double y, double z, float size, int argb) {
            mesh.sprite(Mesh.Layer.ADDITIVE, Sprite.GLOW, x, y, z, size, 0f, argb);
        }

        /** A petal quad centered on a point and spanned by two half-axes. */
        void petal(Mesh.Layer layer, double x, double y, double z,
                   float ax, float ay, float az, float bx, float by, float bz, int argb) {
            mesh.plane(layer, Sprite.PETAL, x, y, z, ax, ay, az, bx, by, bz, argb);
        }
    }
}
