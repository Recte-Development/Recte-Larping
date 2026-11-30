package cc.recte.module.impl;

import cc.recte.module.impl.effect.Colors;
import cc.recte.module.impl.effect.EffectFrame;
import cc.recte.module.impl.effect.EffectModule;
import cc.recte.module.impl.effect.EffectWorld;
import cc.recte.module.impl.effect.Easing;
import cc.recte.module.impl.effect.Mesh;
import cc.recte.module.impl.effect.PlayerState;
import cc.recte.module.impl.effect.Splines;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ColorSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;

/**
 * An energy ribbon following the blade of the sword in your first-person hands while you swing. Versions
 * report each hand's blade line in view space while drawing the item, then let this draw the ribbons in the
 * same hand pass, so the trail stays locked to the screen like the weapon.
 */
public final class AstralWeaponTrails extends EffectModule {
    public static final int MAIN_HAND = 0;
    public static final int OFF_HAND = 1;
    /** Samples kept per hand; the reference's default effects quality keeps 45. */
    private static final int SAMPLES = 45;
    private static final int SUBDIVISIONS = 3;
    private static final int VOID_BODY = 0xFF070414;
    /** The body across the ribbon, from its inner edge (1) to its leading edge (0), and its strength there. */
    private static final float[] BODY_STOPS = {1f, 0.8f, 0.12f, 0f};
    private static final float[] BODY_STRENGTH = {0f, 0.09f, 0.32f, 0.05f};
    private static final float[] VOID_BODY_STRENGTH = {0f, 0.68f, 0.85f, 0.05f};

    private final ModeSetting style = add(new ModeSetting("Style", "Energy ribbon appearance", "Astral",
            "Astral", "Prismatic", "Void"));
    private final NumberSetting duration = add(new NumberSetting("Trail Duration", "Seconds of recent blade motion",
            0.28, 0.1, 0.7, 0.02));
    private final NumberSetting width = add(new NumberSetting("Width", "Ribbon span along the actual blade",
            0.65, 0.15, 1, 0.05));
    private final NumberSetting intensity = add(new NumberSetting("Intensity", "Body and leading edge brightness",
            1, 0.2, 2, 0.1));
    private final BooleanSetting themeColors = add(new BooleanSetting("Theme Colors", "Use the current theme palette",
            true));
    private final ColorSetting primaryColor = add(new ColorSetting("Primary Color", "Leading energy color", 0xFF79DFFF));
    private final ColorSetting secondaryColor = add(new ColorSetting("Secondary Color", "Fading wake color",
            0xFF747DFF));
    private final BooleanSetting bloom = add(new BooleanSetting("Bloom", "Soft emissive halo on the hand ribbon",
            true));
    private final BooleanSetting sparks = add(new BooleanSetting("Sparks", "Small streaks separating from the swing",
            true));
    private final BooleanSetting firstPerson = add(new BooleanSetting("First Person",
            "Show trails on the local rendered weapon", true));
    private final BooleanSetting motionSmoothing = add(new BooleanSetting("Motion Smoothing",
            "Curve between captured blade poses", true));

    private final Hand[] hands = {new Hand(), new Hand()};
    private final double[] curve = new double[3];
    private Rib rib = new Rib();
    private Rib nextRib = new Rib();
    private int ticks;
    private boolean placed;
    private double lastX, lastY, lastZ;

    public AstralWeaponTrails() {
        super("Astral Weapon Trails", "Glowing trails that follow your sword or knife");
        primaryColor.visibleWhen(() -> !themeColors.isOn());
        secondaryColor.visibleWhen(() -> !themeColors.isOn());
        style.onChange(this::clear);
        firstPerson.onChange(this::clear);
    }

    @Override
    public void clear() {
        for (Hand hand : hands) {
            hand.clear();
        }
        placed = false;
    }

    @Override
    public void tick(EffectWorld world) {
        ticks++;
        PlayerState p = world.player();
        double dx = p.x - lastX;
        double dy = p.y - lastY;
        double dz = p.z - lastZ;
        if (!p.alive || (placed && dx * dx + dy * dy + dz * dz > 64)) {
            clear();
        }
        placed = true;
        lastX = p.x;
        lastY = p.y;
        lastZ = p.z;
        float now = ticks * 0.05f;
        for (Hand hand : hands) {
            hand.prune(now - duration.floatValue());
        }
    }

    @Override
    public void render(EffectFrame frame, Mesh mesh) {
    }

    /** Whether the version should report blades at all. */
    public boolean wantsFirstPerson() {
        return isEnabled() && firstPerson.isOn();
    }

    /**
     * One hand's blade this frame, in view space, while its sword is drawn in first person. {@code item} only
     * identifies the held stack: a different one starts the hand's trail over. {@code swing} is the attack
     * animation, 0 at rest.
     */
    public void capture(int hand, Object item, float rootX, float rootY, float rootZ, float tipX, float tipY,
                        float tipZ, float swing, float partialTicks) {
        hands[hand].update(item, rootX, rootY, rootZ, tipX, tipY, tipZ, (ticks + partialTicks) * 0.05f, swing,
                duration.floatValue());
    }

    /** Adds both hands' ribbons and sparks to a mesh begun with an identity view-space frame. */
    public void drawHands(Mesh mesh, float partialTicks) {
        if (!wantsFirstPerson()) {
            return;
        }
        float now = (ticks + partialTicks) * 0.05f;
        int primary = themeColors.isOn() ? Colors.THEME_PRIMARY : primaryColor.argb();
        int secondary = themeColors.isOn() ? Colors.THEME_SECONDARY : secondaryColor.argb();
        for (Hand hand : hands) {
            drawHand(mesh, hand, now, primary, secondary);
        }
    }

    private void drawHand(Mesh mesh, Hand hand, float now, int primary, int secondary) {
        int n = hand.count;
        float span = duration.floatValue();
        if (n < 2 || now - hand.time(n - 1) >= span) {
            return;
        }
        int steps = motionSmoothing.isOn() ? SUBDIVISIONS : 1;
        for (int i = 1; i < n; i++) {
            int stroke = hand.stroke(i);
            if (hand.stroke(i - 1) != stroke || hand.tipDistanceSq(i - 1, i) < 1e-9) {
                continue;
            }
            int strokeStart = i - 1;
            while (strokeStart > 0 && hand.stroke(strokeStart - 1) == stroke) {
                strokeStart--;
            }
            int strokeEnd = i;
            while (strokeEnd + 1 < n && hand.stroke(strokeEnd + 1) == stroke) {
                strokeEnd++;
            }
            int before = i >= 2 && hand.stroke(i - 2) == stroke ? i - 2 : i - 1;
            int after = i + 1 < n && hand.stroke(i + 1) == stroke ? i + 1 : i;
            buildRib(hand, i, 0f, before, after, strokeStart, strokeEnd, now, span, primary, secondary, rib);
            for (int s = 1; s <= steps; s++) {
                float u = (float) s / steps;
                buildRib(hand, i, u, before, after, strokeStart, strokeEnd, now, span, primary, secondary, nextRib);
                joinRibs(mesh, rib, nextRib, secondary);
                Rib done = rib;
                rib = nextRib;
                nextRib = done;
            }
            if (sparks.isOn() && i >= 2 && hand.serial(i) % 7 == 0) {
                spark(mesh, hand, i, now, span, primary);
            }
        }
    }

    /** The blade cross-section at {@code u} between samples i-1 and i: where its edge is, how wide and how bright. */
    private void buildRib(Hand hand, int i, float u, int before, int after, int strokeStart, int strokeEnd,
                          float now, float span, int primary, int secondary, Rib out) {
        int a = i - 1;
        float tipX = interpolate(hand, 0, before, a, i, after, u, 0);
        float tipY = interpolate(hand, 0, before, a, i, after, u, 1);
        float tipZ = interpolate(hand, 0, before, a, i, after, u, 2);
        float rootX = interpolate(hand, 3, before, a, i, after, u, 0);
        float rootY = interpolate(hand, 3, before, a, i, after, u, 1);
        float rootZ = interpolate(hand, 3, before, a, i, after, u, 2);
        float ax = rootX - tipX;
        float ay = rootY - tipY;
        float az = rootZ - tipZ;
        float length = (float) Math.sqrt(ax * ax + ay * ay + az * az);
        if (length < 1e-8f) {
            ax = 0f;
            ay = -1f;
            az = 0f;
        } else {
            ax /= length;
            ay /= length;
            az /= length;
        }
        float time = hand.time(a) + (hand.time(i) - hand.time(a)) * u;
        float age = Easing.clamp01((now - time) / span);
        float position = (a - strokeStart) + u;
        float fade = Easing.smooth(position / Math.max(1f, 0.2f * (strokeEnd - strokeStart)));
        float opacity = (float) Math.pow(1f - age, 1.65) * fade;
        float ribWidth = length * width.floatValue() * (0.78f + 0.22f * (float) Math.cos(3f * age))
                * (float) Math.sqrt(opacity);
        if (style.is("Void")) {
            ribWidth *= 0.7f + 0.3f * (1f - age);
        }
        int shade = Colors.lerp(secondary, primary, 1f - 0.8f * age);
        if (style.is("Prismatic")) {
            float hue = (0.53f + 0.35f * age + 0.08f * now) % 1f;
            shade = Colors.lerp(shade, Colors.hsb(hue, 0.5f, 1f), 0.45f);
        }
        out.tipX = tipX;
        out.tipY = tipY;
        out.tipZ = tipZ;
        out.axisX = ax;
        out.axisY = ay;
        out.axisZ = az;
        out.width = ribWidth;
        out.opacity = opacity * intensity.floatValue();
        out.color = shade;
        out.serial = hand.serial(a) + (hand.serial(i) - hand.serial(a)) * u;
    }

    /** One coordinate of the tip (offset 0) or root (offset 3) path, on a centripetal spline when smoothing. */
    private float interpolate(Hand hand, int offset, int before, int a, int b, int after, float u, int axis) {
        if (!motionSmoothing.isOn()) {
            return hand.point(a, offset + axis) + (hand.point(b, offset + axis) - hand.point(a, offset + axis)) * u;
        }
        Splines.centripetal(hand.point(before, offset), hand.point(before, offset + 1), hand.point(before, offset + 2),
                hand.point(a, offset), hand.point(a, offset + 1), hand.point(a, offset + 2),
                hand.point(b, offset), hand.point(b, offset + 1), hand.point(b, offset + 2),
                hand.point(after, offset), hand.point(after, offset + 1), hand.point(after, offset + 2), u, curve);
        return (float) curve[axis];
    }

    /** The ribbon between two ribs: a translucent body across the blade and glowing lines along it. */
    private void joinRibs(Mesh mesh, Rib a, Rib b, int secondary) {
        if (a.width < 1e-7f && b.width < 1e-7f) {
            return;
        }
        boolean isVoid = style.is("Void");
        int bodyA = isVoid ? Colors.lerp(a.color, VOID_BODY, 0.95f) : a.color;
        int bodyB = isVoid ? Colors.lerp(b.color, VOID_BODY, 0.95f) : b.color;
        float[] strength = isVoid ? VOID_BODY_STRENGTH : BODY_STRENGTH;
        for (int k = 0; k < 3; k++) {
            float f0 = BODY_STOPS[k];
            float f1 = BODY_STOPS[k + 1];
            mesh.quad(Mesh.Layer.ALPHA,
                    a.x(f0), a.y(f0), a.z(f0), Colors.scaleAlpha(bodyA, a.opacity * strength[k]),
                    b.x(f0), b.y(f0), b.z(f0), Colors.scaleAlpha(bodyB, b.opacity * strength[k]),
                    b.x(f1), b.y(f1), b.z(f1), Colors.scaleAlpha(bodyB, b.opacity * strength[k + 1]),
                    a.x(f1), a.y(f1), a.z(f1), Colors.scaleAlpha(bodyA, a.opacity * strength[k + 1]));
        }
        boolean prismatic = style.is("Prismatic");
        float line = prismatic ? 0.009f : 0.014f;
        band(mesh, a, b, 0f, line, Colors.whiten(a.color, 0.72f), Colors.whiten(b.color, 0.72f), 0.92f, 0.92f);
        band(mesh, a, b, 0.56f, 0.46f * line, a.color, b.color, 0.34f, 0.34f);
        if (isVoid) {
            band(mesh, a, b, 0.95f, 0.65f * line, a.color, b.color, 0.7f, 0.7f);
        }
        if (prismatic) {
            band(mesh, a, b, 0.84f, 0.5f * line, Colors.lerp(a.color, secondary, 0.7f),
                    Colors.lerp(b.color, secondary, 0.7f), flicker(a.serial), flicker(b.serial));
        }
        if (bloom.isOn()) {
            band(mesh, a, b, 0f, 4.5f * line, a.color, b.color, 0.085f, 0.085f);
            band(mesh, a, b, 0f, 2.5f * line, a.color, b.color, 0.13f, 0.13f);
        }
    }

    private static float flicker(float serial) {
        float s = Math.max(0f, (float) Math.sin(1.3f * serial));
        return 0.48f * s * s;
    }

    /** A line along the blade at fraction f of the ribbon width, {@code thickness} across, added as light. */
    private static void band(Mesh mesh, Rib a, Rib b, float f, float thickness, int shadeA, int shadeB,
                             float strengthA, float strengthB) {
        float halfA = 0.5f * thickness * (float) Math.sqrt(Math.max(0f, a.opacity));
        float halfB = 0.5f * thickness * (float) Math.sqrt(Math.max(0f, b.opacity));
        int colorA = Colors.scaleAlpha(shadeA, a.opacity * strengthA);
        int colorB = Colors.scaleAlpha(shadeB, b.opacity * strengthB);
        mesh.quad(Mesh.Layer.ADDITIVE,
                a.x(f) - a.axisX * halfA, a.y(f) - a.axisY * halfA, a.z(f) - a.axisZ * halfA, colorA,
                b.x(f) - b.axisX * halfB, b.y(f) - b.axisY * halfB, b.z(f) - b.axisZ * halfB, colorB,
                b.x(f) + b.axisX * halfB, b.y(f) + b.axisY * halfB, b.z(f) + b.axisZ * halfB, colorB,
                a.x(f) + a.axisX * halfA, a.y(f) + a.axisY * halfA, a.z(f) + a.axisZ * halfA, colorA);
    }

    /** A short streak thrown off the blade tip, falling as it fades. */
    private void spark(Mesh mesh, Hand hand, int i, float now, float span, int primary) {
        float age = now - hand.time(i);
        float life = Math.min(0.3f, 1.2f * span);
        if (age < 0f || age >= life) {
            return;
        }
        float dx = hand.point(i, 0) - hand.point(i - 1, 0);
        float dy = hand.point(i, 1) - hand.point(i - 1, 1);
        float dz = hand.point(i, 2) - hand.point(i - 1, 2);
        float moved = dx * dx + dy * dy + dz * dz;
        if (moved < 1e-4f) {
            return;
        }
        moved = (float) Math.sqrt(moved);
        float bx = hand.point(i, 3) - hand.point(i, 0);
        float by = hand.point(i, 4) - hand.point(i, 1);
        float bz = hand.point(i, 5) - hand.point(i, 2);
        float bladeLength = (float) Math.sqrt(bx * bx + by * by + bz * bz);
        if (bladeLength > 1e-6f) {
            bx /= bladeLength;
            by /= bladeLength;
        }
        float side = hand.serial(i) % 2 == 0 ? -1f : 1f;
        float vx = 0.3f * dx / moved + 0.25f * side * by;
        float vy = 0.3f * dy / moved - 0.25f * side * bx;
        float vz = 0.3f * dz / moved;
        double headX = hand.point(i, 0) + vx * age;
        double headY = hand.point(i, 1) + vy * age - 0.18f * age * age;
        double headZ = hand.point(i, 2) + vz * age;
        double tailX = headX - 0.035f * vx;
        double tailY = headY - 0.035f * vy;
        double tailZ = headZ - 0.035f * vz;
        float half = 0.0025f * (1f - age / life);
        float across = (float) Math.sqrt(vx * vx + vy * vy);
        float nx = across > 1e-6f ? -vy / across * half : half;
        float ny = across > 1e-6f ? vx / across * half : 0f;
        int head = Colors.scaleAlpha(Colors.whiten(primary, 0.55f), (1f - age / life) * intensity.floatValue() * 0.8f);
        mesh.quad(Mesh.Layer.ADDITIVE, headX + nx, headY + ny, headZ, head, tailX + nx, tailY + ny, tailZ, 0,
                tailX - nx, tailY - ny, tailZ, 0, headX - nx, headY - ny, headZ, head);
    }

    /**
     * A cross-section of the ribbon: its leading edge where the blade tip passed, the direction back along the
     * blade, and its width, brightness and color there.
     */
    private static final class Rib {
        float tipX, tipY, tipZ;
        float axisX, axisY, axisZ;
        float width;
        float opacity;
        int color;
        /** The sample serial, interpolated, which pins the Prismatic flicker to the samples. */
        float serial;

        /** The point at fraction f of the width back from the leading edge. */
        double x(float f) {
            return tipX + axisX * width * f;
        }

        double y(float f) {
            return tipY + axisY * width * f;
        }

        double z(float f) {
            return tipZ + axisZ * width * f;
        }
    }

    /** One hand's recent blade samples, oldest first, grouped into strokes that each start a new swing. */
    private static final class Hand {
        private final float[] points = new float[SAMPLES * 6];
        private final float[] times = new float[SAMPLES];
        private final int[] strokes = new int[SAMPLES];
        private final int[] serials = new int[SAMPLES];
        private int first;
        int count;
        private Object item;
        private float lastCall = -1f;
        private boolean swinging;
        private float lastSwing;
        private int stroke;
        private int serial;

        void clear() {
            count = 0;
            first = 0;
            item = null;
            swinging = false;
        }

        void prune(float oldest) {
            while (count > 0 && times[first] < oldest) {
                first = (first + 1) % SAMPLES;
                count--;
            }
        }

        void update(Object held, float rootX, float rootY, float rootZ, float tipX, float tipY, float tipZ,
                    float now, float swing, float span) {
            if (held != item || now - lastCall > 0.25f || now < lastCall
                    || !finite(rootX, rootY, rootZ) || !finite(tipX, tipY, tipZ)) {
                clear();
                item = held;
            }
            lastCall = now;
            prune(now - span);
            if (!(swing > 0f && swing < 1f)) {
                swinging = false;
                return;
            }
            if (!swinging || swing + 0.05f < lastSwing) {
                stroke++;
            }
            swinging = true;
            lastSwing = swing;
            if (count == 0 || stroke(count - 1) != stroke) {
                append(rootX, rootY, rootZ, tipX, tipY, tipZ, now);
                return;
            }
            int last = count - 1;
            float moved = Math.max(distance(last, 3, rootX, rootY, rootZ), distance(last, 0, tipX, tipY, tipZ));
            if (moved > 2.5f) {
                count = 0;
                first = 0;
                stroke++;
                append(rootX, rootY, rootZ, tipX, tipY, tipZ, now);
                return;
            }
            float gap = now - time(last);
            if (gap <= 1e-7f || (moved < 0.012f && gap < 0.045f) || moved < 0.001f) {
                return;
            }
            int steps = Math.max(1, Math.min(6, (int) Math.ceil(moved / 0.09f)));
            float lastRootX = point(last, 3);
            float lastRootY = point(last, 4);
            float lastRootZ = point(last, 5);
            float lastTipX = point(last, 0);
            float lastTipY = point(last, 1);
            float lastTipZ = point(last, 2);
            float lastTime = time(last);
            for (int q = 1; q <= steps; q++) {
                float k = (float) q / steps;
                append(lastRootX + (rootX - lastRootX) * k, lastRootY + (rootY - lastRootY) * k,
                        lastRootZ + (rootZ - lastRootZ) * k, lastTipX + (tipX - lastTipX) * k,
                        lastTipY + (tipY - lastTipY) * k, lastTipZ + (tipZ - lastTipZ) * k,
                        lastTime + (now - lastTime) * k);
            }
        }

        private void append(float rootX, float rootY, float rootZ, float tipX, float tipY, float tipZ, float time) {
            if (count == SAMPLES) {
                first = (first + 1) % SAMPLES;
                count--;
            }
            int slot = (first + count) % SAMPLES;
            points[slot * 6] = tipX;
            points[slot * 6 + 1] = tipY;
            points[slot * 6 + 2] = tipZ;
            points[slot * 6 + 3] = rootX;
            points[slot * 6 + 4] = rootY;
            points[slot * 6 + 5] = rootZ;
            times[slot] = time;
            strokes[slot] = stroke;
            serials[slot] = ++serial;
            count++;
        }

        /** Coordinate {@code index} of sample i: tip x, y, z then root x, y, z. */
        float point(int i, int index) {
            return points[((first + i) % SAMPLES) * 6 + index];
        }

        float time(int i) {
            return times[(first + i) % SAMPLES];
        }

        int stroke(int i) {
            return strokes[(first + i) % SAMPLES];
        }

        int serial(int i) {
            return serials[(first + i) % SAMPLES];
        }

        float tipDistanceSq(int a, int b) {
            float dx = point(b, 0) - point(a, 0);
            float dy = point(b, 1) - point(a, 1);
            float dz = point(b, 2) - point(a, 2);
            return dx * dx + dy * dy + dz * dz;
        }

        private float distance(int i, int offset, float x, float y, float z) {
            float dx = x - point(i, offset);
            float dy = y - point(i, offset + 1);
            float dz = z - point(i, offset + 2);
            return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        }

        private static boolean finite(float x, float y, float z) {
            return !Float.isNaN(x + y + z) && !Float.isInfinite(x + y + z);
        }
    }
}
