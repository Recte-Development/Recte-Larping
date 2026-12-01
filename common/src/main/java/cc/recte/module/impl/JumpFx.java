package cc.recte.module.impl;

import cc.recte.module.impl.effect.Colors;
import cc.recte.module.impl.effect.Easing;
import cc.recte.module.impl.effect.EffectFrame;
import cc.recte.module.impl.effect.EffectModule;
import cc.recte.module.impl.effect.EffectWorld;
import cc.recte.module.impl.effect.Mesh;
import cc.recte.module.impl.effect.PlayerState;
import cc.recte.module.impl.effect.Sprite;
import cc.recte.module.impl.effect.VanillaParticle;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ColorSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Effects where you jump or land: outlines of the blocks around you lit by a wave, a hexagram growing on the
 * ground, a glowing circle, or a ring of Minecraft particles. Only the local player triggers them.
 */
public final class JumpFx extends EffectModule {
    private static final List<String> CIRCLE_STYLES = Arrays.asList(
            "Ripple", "Shockwave", "Rune", "Bloom", "Corona", "Vortex", "Spectrum");
    private static final List<String> PARTICLE_MODES = Arrays.asList(
            "Cloud", "End Rod", "Crit", "Flame", "Soul Flame", "Happy Villager");
    private static final VanillaParticle[] PARTICLES = {
            VanillaParticle.CLOUD, VanillaParticle.END_ROD, VanillaParticle.CRIT,
            VanillaParticle.FLAME, VanillaParticle.SOUL_FIRE_FLAME, VanillaParticle.HAPPY_VILLAGER};
    private static final int MAX_PULSES = 6;
    private static final int MAX_CIRCLES = 6;
    private static final float TWO_PI = (float) (Math.PI * 2);

    private final ModeSetting mode = add(new ModeSetting("Mode", "Terrain outlines, stars and Clarity jump effects",
            "Star of David", "Terrain", "Star of David", "Ripple", "Shockwave", "Rune", "Bloom", "Corona", "Vortex",
            "Spectrum",
            "Cloud", "End Rod", "Crit", "Flame", "Soul Flame", "Happy Villager"));
    private final ModeSetting trigger = add(new ModeSetting("Trigger", "Movement transition", "Land",
            "Jump", "Land", "Both"));
    private final BooleanSetting onlySprinting = add(new BooleanSetting("Only Sprinting",
            "Emit effects only while sprinting", false));
    private final NumberSetting maximumRadius = add(new NumberSetting("Maximum Radius", "Blocks", 1, 1, 8, 0.25));
    private final NumberSetting pulseDuration = add(new NumberSetting("Pulse Duration", "Seconds", 1, 0.3, 3, 0.05));
    private final NumberSetting waveWidth = add(new NumberSetting("Wave Width", "Soft wave band in blocks",
            0.9, 0.5, 3, 0.05));
    private final NumberSetting outlineThickness = add(new NumberSetting("Outline Thickness",
            "World-space stroke width", 0.04, 0.005, 0.08, 0.005));
    private final NumberSetting circleSize = add(new NumberSetting("Circle Size", "Circle scale in blocks",
            1.6, 0.5, 6, 0.1));
    private final NumberSetting circleDuration = add(new NumberSetting("Circle Duration", "Seconds",
            0.9, 0.2, 3, 0.1));
    private final BooleanSetting circleThroughWalls = add(new BooleanSetting("Circle Through Walls",
            "Show circles through terrain", false));
    private final NumberSetting radius = add(new NumberSetting("Radius", "Particle ring radius in blocks",
            0.6, 0.1, 3, 0.1));
    private final NumberSetting points = add(new NumberSetting("Points", "Particles per jump or landing",
            16, 4, 64, 1));
    private final ModeSetting colorTheme = add(new ModeSetting("Color Theme", "Theme gradient, white or custom color",
            "Custom", "Theme", "White", "Custom"));
    private final ColorSetting color = add(new ColorSetting("Color", "Custom outline color", 0xFF1800FF));
    private final NumberSetting opacity = add(new NumberSetting("Opacity", "Outline opacity", 0.35, 0.05, 1, 0.05));
    private final NumberSetting glowIntensity = add(new NumberSetting("Glow Intensity",
            "Soft strokes and quality-controlled bloom", 2, 0, 2, 0.05));
    private final ColorSetting circleColor = add(new ColorSetting("Circle Colour", "Primary circle color",
            0xFF6FC3FF));
    private final ColorSetting circleColor2 = add(new ColorSetting("Circle Colour 2", "Secondary circle color",
            0xFFC77DFF));

    private final Random random = new Random();
    private final ArrayDeque<Pulse> pulses = new ArrayDeque<Pulse>();
    private final ArrayDeque<Circle> circles = new ArrayDeque<Circle>();
    private final CirclePainter painter = new CirclePainter();
    private int ticks;
    private boolean sampled;
    private boolean lastEligible;
    private boolean lastOnGround;
    private double lastX, lastY, lastZ;
    private boolean armed;
    private boolean movedAirborne;
    private boolean hasTakeoff;
    private double takeoffX, takeoffY, takeoffZ;

    public JumpFx() {
        super("JumpFX", "Adds glowing effects when you jump and land");
        maximumRadius.visibleWhen(this::lineMode);
        pulseDuration.visibleWhen(this::lineMode);
        waveWidth.visibleWhen(this::lineMode);
        outlineThickness.visibleWhen(this::lineMode);
        colorTheme.visibleWhen(this::lineMode);
        color.visibleWhen(() -> lineMode() && colorTheme.is("Custom"));
        opacity.visibleWhen(this::lineMode);
        glowIntensity.visibleWhen(() -> lineMode() || circleMode());
        circleColor.visibleWhen(this::circleMode);
        circleColor2.visibleWhen(this::circleMode);
        circleSize.visibleWhen(this::circleMode);
        circleDuration.visibleWhen(this::circleMode);
        circleThroughWalls.visibleWhen(this::circleMode);
        radius.visibleWhen(this::particleMode);
        points.visibleWhen(this::particleMode);
        onlySprinting.visibleWhen(() -> circleMode() || particleMode());
        mode.onChange(() -> {
            pulses.clear();
            circles.clear();
        });
    }

    private boolean lineMode() {
        return mode.is("Terrain") || mode.is("Star of David");
    }

    private boolean circleMode() {
        return CIRCLE_STYLES.contains(mode.get());
    }

    private boolean particleMode() {
        return PARTICLE_MODES.contains(mode.get());
    }

    @Override
    public void clear() {
        pulses.clear();
        circles.clear();
        resetTrigger();
        sampled = false;
    }

    private void resetTrigger() {
        armed = false;
        movedAirborne = false;
        hasTakeoff = false;
    }

    @Override
    public void tick(EffectWorld world) {
        ticks++;
        float now = ticks * 0.05f;
        for (Iterator<Pulse> it = pulses.iterator(); it.hasNext(); ) {
            Pulse pulse = it.next();
            if (now - pulse.born >= pulse.duration) {
                it.remove();
            }
        }
        float circleSeconds = circleDuration.floatValue();
        for (Iterator<Circle> it = circles.iterator(); it.hasNext(); ) {
            if (now - it.next().born >= circleSeconds) {
                it.remove();
            }
        }
        PlayerState p = world.player();
        if (p.teleported) {
            pulses.clear();
            circles.clear();
            resetTrigger();
            sampled = false;
        }
        boolean eligible = p.alive && !p.spectator && !p.inWater && !p.inLava && !p.onLadder && !p.riding
                && !p.gliding && !p.flying;
        // The jump happened during this tick, from where the last tick ended.
        if (p.jumped && sampled && eligible && lastEligible && lastOnGround && armed) {
            hasTakeoff = true;
            takeoffX = lastX;
            takeoffY = lastY;
            takeoffZ = lastZ;
        }
        String event = null;
        double distanceSq = (p.x - lastX) * (p.x - lastX) + (p.y - lastY) * (p.y - lastY) + (p.z - lastZ) * (p.z - lastZ);
        if (!sampled || !eligible || !lastEligible || distanceSq > 16) {
            resetTrigger();
        } else if (p.onGround) {
            if (armed && movedAirborne) {
                event = "Land";
            }
            armed = true;
            movedAirborne = false;
            hasTakeoff = false;
        } else if (armed) {
            if (hasTakeoff && p.y > takeoffY + 0.001) {
                event = "Jump";
            }
            movedAirborne |= distanceSq > 1e-6;
            hasTakeoff = false;
        }
        if (event != null && (trigger.is("Both") || trigger.is(event))) {
            boolean jump = event.equals("Jump");
            dispatch(world, jump ? takeoffX : p.x, jump ? takeoffY : p.y, jump ? takeoffZ : p.z, now, p.sprinting);
        }
        sampled = true;
        lastEligible = eligible;
        lastOnGround = p.onGround;
        lastX = p.x;
        lastY = p.y;
        lastZ = p.z;
    }

    private void dispatch(EffectWorld world, double x, double y, double z, float now, boolean sprinting) {
        if (lineMode()) {
            if (pulses.size() == MAX_PULSES) {
                pulses.removeFirst();
            }
            pulses.addLast(new Pulse(world, x, y, z, now));
            return;
        }
        if (onlySprinting.isOn() && !sprinting) {
            return;
        }
        if (circleMode()) {
            if (circles.size() == MAX_CIRCLES) {
                circles.removeFirst();
            }
            circles.addLast(new Circle(x, y, z, now, random.nextFloat()));
            return;
        }
        VanillaParticle particle = PARTICLES[PARTICLE_MODES.indexOf(mode.get())];
        int count = points.intValue();
        double ringRadius = radius.get();
        for (int i = 0; i < count; i++) {
            double angle = Math.PI * 2 * i / count;
            world.spawnParticle(particle, x + ringRadius * Math.cos(angle), y + 0.05, z + ringRadius * Math.sin(angle),
                    0, 0.02, 0);
        }
    }

    @Override
    public void render(EffectFrame frame, Mesh mesh) {
        float now = (ticks + frame.partialTicks) * 0.05f;
        float tau = (float) (frame.time % 3600.0);
        for (Circle circle : circles) {
            float t = (now - circle.born) / circleDuration.floatValue();
            if (t >= 0f && t < 1f) {
                drawCircle(mesh, circle, t, tau);
            }
        }
        for (Pulse pulse : pulses) {
            pulse.draw(mesh, now - pulse.born);
        }
    }

    // ---- Circle styles: rings, fills and strips laid flat on the ground in units of Circle Size.

    private void drawCircle(Mesh mesh, Circle circle, float t, float tau) {
        CirclePainter p = painter;
        p.mesh = mesh;
        p.layer = circleThroughWalls.isOn() ? Mesh.Layer.ADDITIVE_THROUGH_WALLS : Mesh.Layer.ADDITIVE;
        p.x = circle.x;
        p.y = circle.y + 0.02;
        p.z = circle.z;
        p.scale = circleSize.floatValue();
        p.life = (float) Math.pow(1f - t, 1.4) * smoothstep(0f, 0.06f, t);
        p.glow = Easing.clamp01(0.2f * glowIntensity.floatValue());
        int c1 = circleColor.argb() | 0xFF000000;
        int c2 = circleColor2.argb() | 0xFF000000;
        float seed = circle.seed;
        String style = mode.get();
        if (style.equals("Ripple")) {
            ripple(p, t, c1, c2);
        } else if (style.equals("Shockwave")) {
            shockwave(p, t, c1, c2, seed);
        } else if (style.equals("Rune")) {
            rune(p, t, c1, c2, seed, tau);
        } else if (style.equals("Bloom")) {
            bloom(p, t, c1, c2, seed, tau);
        } else if (style.equals("Corona")) {
            corona(p, t, c1, c2, seed, tau);
        } else if (style.equals("Vortex")) {
            vortex(p, t, c1, c2, seed, tau);
        } else {
            spectrum(p, t, c1, c2, seed, tau);
        }
    }

    /** Three rings ripple out one after another over a faint center. */
    private static void ripple(CirclePainter p, float t, int c1, int c2) {
        for (int i = 0; i < 3; i++) {
            float start = 0.16f * i;
            if (t < start) {
                continue;
            }
            float local = Easing.clamp01((t - start) / (1f - start));
            float ring = 0.05f + 0.9f * Easing.out(local, 2.2f);
            int shade = i == 0 ? c1 : i == 1 ? Colors.lerp(c1, c2, 0.5f) : c2;
            p.gaussRing(ring, 0.03f + 0.03f * local, shade, 1.3f * (1f - local) * (1f - 0.25f * i));
        }
        p.fill(0.6f, c1, 0.12f * (1f - t));
    }

    /** A white-hot front races out over a fading wash, with static spokes inside it. */
    private static void shockwave(CirclePainter p, float t, int c1, int c2, float seed) {
        float front = 0.08f + 0.89f * Easing.out(t, 3f);
        p.gaussRing(front, 0.018f + 0.05f * t, Colors.whiten(c1, 0.55f), 1.6f);
        p.fill(front, c1, 0.4f * (1f - t));
        float spokeStrength = 0.5f * (1f - t);
        float inner = Math.max(0f, front - 0.25f);
        for (int k = 0; k < 23; k++) {
            float angle = (float) ((Math.PI / 2 + TWO_PI * k - 10f * seed) / 23f);
            p.radialStrip(angle, 0f, inner, front, 0.0506f, c2, spokeStrength);
        }
    }

    /** A rune circle turning slowly: rings, a segmented band with glyph blocks, and a hexagram inside. */
    private static void rune(CirclePainter p, float t, int c1, int c2, float seed, float tau) {
        float rotation = 0.6f * tau + TWO_PI * seed;
        float reveal = smoothstep(0f, 0.25f, t);
        float start = -rotation;
        float end = start + reveal * TWO_PI;
        if (reveal > 0f) {
            p.arcBand(Sprite.BAND, 0.93f, 0.0384f, start, end, runeColor(c1, c2, 0.93f), 1.3f);
            p.arcBand(Sprite.BAND, 0.86f, 0.024f, start, end, runeColor(c1, c2, 0.86f), 0.8f * 1.3f);
            p.arcBand(Sprite.BAND, 0.52f, 0.024f, start, end, runeColor(c1, c2, 0.52f), 1.3f);
            int bandColor = runeColor(c1, c2, 0.895f);
            for (int n = 0; n < 72; n++) {
                float a0 = TWO_PI * (n + 0.08f) / 72f;
                float a1 = TWO_PI * (n + 0.92f) / 72f;
                if (a0 < reveal * TWO_PI) {
                    p.arcBand(Sprite.BAND_CORE, 0.895f, 0.07f, start + a0, start + Math.min(a1, reveal * TWO_PI),
                            bandColor, 0.6f * 1.3f);
                }
            }
            int glyphSeed = (int) Math.floor(50f * seed);
            for (int n = 0; n < 36; n++) {
                float a0 = TWO_PI * (n + 0.15f) / 36f;
                if (hash(n + glyphSeed) >= 0.35f && a0 < reveal * TWO_PI) {
                    float a1 = Math.min(TWO_PI * (n + 0.85f) / 36f, reveal * TWO_PI);
                    p.arcBand(Sprite.WHITE, 0.895f, 0.04f, start + a0, start + a1, bandColor, 0.9f * 1.3f);
                }
            }
            float turn = -0.9f * tau;
            int starColor = runeColor(c1, c2, 0.4f);
            for (int k = 0; k < 6; k++) {
                // Two equilateral triangles, one pointing each way: the edges join every other corner.
                float a = turn + (float) (Math.PI / 2) + (k / 3) * (float) Math.PI + (k % 3) * TWO_PI / 3f;
                float b = turn + (float) (Math.PI / 2) + (k / 3) * (float) Math.PI + ((k % 3) + 1) * TWO_PI / 3f;
                p.flatLine(0.508f * (float) Math.cos(a), 0.508f * (float) Math.sin(a),
                        0.508f * (float) Math.cos(b), 0.508f * (float) Math.sin(b), 0.0288f, starColor, 1.3f * reveal);
            }
        }
        p.fill(0.93f, runeColor(c1, c2, 0.5f), 0.08f);
    }

    private static int runeColor(int c1, int c2, float r) {
        return Colors.lerp(c1, c2, smoothstep(0.4f, 0.95f, r));
    }

    /** Two layers of petals open from the center and turn against each other inside a rim. */
    private static void bloom(CirclePainter p, float t, int c1, int c2, float seed, float tau) {
        float open = Easing.out(smoothstep(0f, 0.55f, t), 3f);
        if (open > 0f) {
            float turnA = -(0.35f * tau + TWO_PI * seed + 0.8f * open);
            for (int k = 0; k < 6; k++) {
                p.petal(turnA + k * TWO_PI / 6f, 0.9f * open, 1f, c1, c2);
            }
            float turnB = 0.455f * tau + TWO_PI * seed + 0.26f;
            for (int k = 0; k < 12; k++) {
                p.petal(turnB + k * TWO_PI / 12f, 0.58f * open, 0.65f, c1, c2);
            }
            p.gaussRing(0.93f * open, 0.012f, Colors.lerp(c1, c2, smoothstep(0.1f, 0.9f, 0.93f * open)), 0.8f);
        }
        p.spot(0.26f, Colors.whiten(c1, 0.7f), 1.2f * (1f - t));
    }

    /** A bright ring with a halo, and rays of random length that flicker outside it. */
    private static void corona(CirclePainter p, float t, int c1, int c2, float seed, float tau) {
        float grow = Easing.out(smoothstep(0f, 0.35f, t), 3f);
        float ring = 0.5f * grow;
        p.gaussRing(ring, 0.022f, Colors.whiten(c1, 0.6f), 1.6f);
        p.gaussRing(ring, 0.2f, c1, 0.25f);
        for (int set = 0; set < 2; set++) {
            int count = set == 0 ? 24 : 37;
            float weight = set == 0 ? 1f : 0.6f;
            for (int m = 0; m < count; m++) {
                float angle = (TWO_PI * m - 6f * seed - 1.3f * set) / count;
                float j = hash(m + 40f * seed + 9f * set);
                float reach = ring + (0.25f + 0.4f * j) * grow * (0.8f + 0.2f * (float) Math.sin(6f * tau + 20f * j));
                p.ray(angle, ring, reach, 0.39f / count, c1, Colors.lerp(c1, c2, smoothstep(ring, ring + 0.5f, reach)),
                        1.1f * weight);
            }
        }
    }

    /** Spiral arms wind in toward a core that bursts into a ring. */
    private static void vortex(CirclePainter p, float t, int c1, int c2, float seed, float tau) {
        float in = smoothstep(0f, 0.45f, t);
        float out = smoothstep(0.45f, 1f, t);
        float twist = 1.5f + 6f * (1f - in);
        float spin = 2.5f * tau + TWO_PI * seed;
        float reach = 1f - 0.75f * in;
        if (out < 1f) {
            for (int set = 0; set < 2; set++) {
                for (int k = 0; k < 3; k++) {
                    p.spiralArm(k, set == 0 ? -twist : twist, set == 0 ? spin : 0.7f * spin, reach, 1f - out,
                            set == 0 ? 1.2f : 0.6f, c1, c2);
                }
            }
        }
        p.spot((float) Math.sqrt(0.01f + 0.04f * in) * 1.6f, Colors.whiten(c1, 0.7f), in * (1f - out) * 1.5f);
        if (out > 0.001f) {
            p.gaussRing(0.1f + 0.9f * Easing.out(out, 3f), 0.03f + 0.04f * out, Colors.whiten(c1, 0.7f),
                    (1f - out) * 1.4f);
        }
    }

    /** Three rings split apart as they spread, with glitter running around the outer one. */
    private static void spectrum(CirclePainter p, float t, int c1, int c2, float seed, float tau) {
        float ring = 0.06f + 0.88f * Easing.out(t, 2.4f);
        float split = 0.035f + 0.06f * t;
        int mid = Colors.lerp(c1, c2, 0.5f);
        p.gaussRing(ring, 0.02f, c1, 1.4f);
        p.gaussRing(ring - split, 0.02f, mid, 1f);
        p.gaussRing(ring - 2f * split, 0.025f, c2, 1.2f);
        float roll = (float) Math.floor(12f * tau) + 70f * seed;
        int cells = (int) (TWO_PI * 40f);
        for (int cell = 0; cell < cells; cell++) {
            if (hash(cell + roll) >= 0.93f) {
                p.arcBand(Sprite.GAUSS, ring, 0.18f, cell / 40f, (cell + 1) / 40f, Colors.WHITE, 1.4f);
            }
        }
        p.fill(ring - 2f * split, mid, 0.06f * (1f - t));
    }

    private static float smoothstep(float edge0, float edge1, float x) {
        return Easing.smooth((x - edge0) / (edge1 - edge0));
    }

    private static float hash(float x) {
        float q = fract(0.1031f * x);
        q *= q + 33.33f;
        q *= q + q;
        return fract(q);
    }

    private static float fract(float x) {
        return x - (float) Math.floor(x);
    }

    /** Draws flat shapes around one circle's center; radii and widths are in units of Circle Size. */
    private static final class CirclePainter {
        Mesh mesh;
        Mesh.Layer layer;
        double x, y, z;
        float scale;
        float life;
        /** Strength of the soft copy that stands in for the reference's bloom pass. */
        float glow;

        /** A ring with a Gaussian cross-section, sigma wide on each side. */
        void gaussRing(float radius, float sigma, int rgb, float strength) {
            arcBand(Sprite.GAUSS, radius, 4f * sigma, 0f, TWO_PI, rgb, strength);
            if (glow > 0f) {
                arcBand(Sprite.GAUSS, radius, 12f * sigma, 0f, TWO_PI, rgb, strength * glow * 0.5f);
            }
        }

        void arcBand(Sprite sprite, float radius, float width, float start, float end, int rgb, float strength) {
            if (radius <= 0f) {
                return;
            }
            int segments = Math.max(2, (int) (64f * Math.abs(end - start) / TWO_PI));
            mesh.arc(layer, sprite, x, y, z, 1f, 0f, 0f, 0f, 0f, 1f, radius * scale, width * scale, start, end,
                    segments, shade(rgb, strength));
        }

        /** A disc fading from its center to its rim. */
        void fill(float radius, int rgb, float strength) {
            if (radius > 0f) {
                mesh.disc(layer, x, y, z, 1f, 0f, 0f, 0f, 0f, 1f, radius * scale, 40, shade(rgb, strength));
            }
        }

        /** A soft round glow lying on the ground. */
        void spot(float radius, int rgb, float strength) {
            float r = radius * scale;
            mesh.plane(layer, Sprite.GLOW, x, y, z, r, 0f, 0f, 0f, 0f, r, shade(rgb, strength));
        }

        /** A spoke from the center widening with its angle, full strength to {@code solid}, gone at {@code end}. */
        void radialStrip(float angle, float from, float solid, float end, float angularWidth, int rgb, float strength) {
            float cos = (float) Math.cos(angle);
            float sin = (float) Math.sin(angle);
            int color = shade(rgb, strength);
            point(cos, sin, from, from * angularWidth, color);
            if (solid > from) {
                point(cos, sin, solid, solid * angularWidth, color);
            }
            point(cos, sin, end, end * angularWidth, color & 0x00FFFFFF);
            mesh.ribbonDrawFlat(layer, Sprite.BAND, 0f, 1f, 0f, 1f, 1f, 0f);
            mesh.ribbonClear();
        }

        /** A ray from {@code from} out to {@code to}, fading as it goes and changing color toward its tip. */
        void ray(float angle, float from, float to, float angularWidth, int rgbFrom, int rgbTo, float strength) {
            float cos = (float) Math.cos(angle);
            float sin = (float) Math.sin(angle);
            point(cos, sin, from, from * angularWidth * 2f, shade(rgbFrom, strength));
            point(cos, sin, to, to * angularWidth * 2f, shade(rgbTo, strength) & 0x00FFFFFF);
            mesh.ribbonDrawFlat(layer, Sprite.BAND, 0f, 1f, 0f, 1f, 1f, 0f);
            mesh.ribbonClear();
        }

        /** A straight stroke between two points of the circle's plane. */
        void flatLine(float x0, float z0, float x1, float z1, float width, int rgb, float strength) {
            int color = shade(rgb, strength);
            mesh.ribbonPoint(x + x0 * scale, y, z + z0 * scale, width * scale, color);
            mesh.ribbonPoint(x + x1 * scale, y, z + z1 * scale, width * scale, color);
            mesh.ribbonDrawFlat(layer, Sprite.BAND, 0f, 1f, 0f, 1f, 1f, 0f);
            mesh.ribbonClear();
        }

        /** An elliptical petal from the center out along its axis: a soft outline over a faint fill. */
        void petal(float angle, float length, float weight, int c1, int c2) {
            float half = length * 0.5f;
            float across = 0.16f * length + 0.02f;
            float cos = (float) Math.cos(angle);
            float sin = (float) Math.sin(angle);
            int rgb = Colors.lerp(c1, c2, smoothstep(0.1f, 0.9f, half));
            int outline = shade(rgb, 1.25f * weight);
            float width = 0.12f * (half + across) * scale;
            for (int i = 0; i <= 24; i++) {
                double a = Math.PI * 2 * i / 24;
                float along = half + half * (float) Math.cos(a);
                float side = across * (float) Math.sin(a);
                mesh.ribbonPoint(x + (cos * along - sin * side) * scale, y, z + (sin * along + cos * side) * scale,
                        width, outline);
            }
            mesh.ribbonDrawFlat(layer, Sprite.BAND, 0f, 1f, 0f, 1f, 1f, 0f);
            mesh.ribbonClear();
            float cx = cos * half * scale;
            float cz = sin * half * scale;
            mesh.plane(layer, Sprite.GLOW, x + cx, y, z + cz, cos * half * scale, 0f, sin * half * scale,
                    -sin * across * scale, 0f, cos * across * scale, shade(rgb, 0.18f * 1.25f * weight));
        }

        /**
         * One of three arms of a logarithmic spiral, wound by {@code twist} (its sign sets the direction) and
         * turned by {@code spin}, reaching out to {@code reach}.
         */
        void spiralArm(int arm, float twist, float spin, float reach, float fade, float weight, int c1, int c2) {
            int steps = 18;
            for (int i = 0; i <= steps; i++) {
                float r = 0.02f + (reach - 0.02f) * i / steps;
                float log = (float) Math.log(r + 0.03f);
                float angle = ((float) (Math.PI / 2) + TWO_PI * arm + spin + twist * log) / 3f;
                float mask = smoothstep(reach, reach - 0.35f, r) * fade;
                int rgb = Colors.lerp(c2, c1, smoothstep(0.8f, 0.1f, r));
                mesh.ribbonPoint(x + Math.cos(angle) * r * scale, y, z + Math.sin(angle) * r * scale,
                        (0.21f * r + 0.01f) * scale, shade(rgb, weight * mask));
            }
            mesh.ribbonDrawFlat(layer, Sprite.BAND, 0f, 1f, 0f, 1f, 1f, 0f);
            mesh.ribbonClear();
        }

        private void point(float cos, float sin, float r, float width, int color) {
            mesh.ribbonPoint(x + cos * r * scale, y, z + sin * r * scale, Math.max(width, 0.004f) * scale, color);
        }

        /**
         * Additive color for a strength that already includes the style's weight: below 1 it dims through alpha,
         * above 1 it turns toward white, as an overexposed channel would.
         */
        private int shade(int rgb, float strength) {
            float k = strength * life;
            if (k <= 1f) {
                return Colors.withAlpha(rgb, k);
            }
            return Colors.whiten(rgb | 0xFF000000, Math.min(1f, (k - 1f) * 0.6f));
        }
    }

    private static final class Circle {
        final double x, y, z;
        final float born;
        final float seed;

        Circle(double x, double y, double z, float born, float seed) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.born = born;
            this.seed = seed;
        }
    }

    // ---- Terrain: block outlines around the landing, lit by a soft wave that runs outward. Star of David: a
    // hexagram on the ground that grows out from the landing.

    /** One pulse, with its outline built when it starts and the settings it started with. */
    private final class Pulse {
        /** The hexagram grows and fades as a whole instead of being lit by the wave. */
        final boolean star;
        final float born;
        final float duration;
        final float maxRadius;
        final float wave;
        final float thickness;
        final float pulseOpacity;
        final float glow;
        final int colorFrom;
        final int colorTo;
        /** Per edge: x0, z0, x1, z1, y, distance of its midpoint from the source. */
        final float[] edges;
        final int edgeCount;
        final double originX, originY, originZ;

        Pulse(EffectWorld world, double x, double y, double z, float born) {
            this.born = born;
            duration = pulseDuration.floatValue();
            maxRadius = Math.max(0.5f, Math.min(8f, maximumRadius.floatValue()));
            wave = waveWidth.floatValue();
            thickness = outlineThickness.floatValue();
            pulseOpacity = opacity.floatValue();
            glow = glowIntensity.floatValue();
            if (colorTheme.is("Theme")) {
                colorFrom = Colors.THEME_PRIMARY;
                colorTo = Colors.THEME_SECONDARY;
            } else if (colorTheme.is("White")) {
                colorFrom = colorTo = Colors.WHITE;
            } else {
                colorFrom = colorTo = color.argb();
            }
            originX = x;
            originY = y;
            originZ = z;
            star = mode.is("Star of David");
            List<float[]> found = star ? hexagram() : TerrainOutline.build(world, x, y, z, maxRadius);
            edges = new float[found.size() * 6];
            for (int i = 0; i < found.size(); i++) {
                System.arraycopy(found.get(i), 0, edges, i * 6, 6);
            }
            edgeCount = found.size();
        }

        void draw(Mesh mesh, float age) {
            float t = Easing.clamp01(age / duration);
            if (t >= 1f) {
                return;
            }
            float front = maxRadius * Easing.out(t, 3f);
            float envelope = Easing.smooth(t / 0.06f) * Easing.smooth((1f - t) / 0.3f);
            int shade = Colors.lerp(colorFrom, colorTo, t);
            for (int i = 0; i < edgeCount; i++) {
                int e = i * 6;
                float distance = edges[e + 5];
                if (!star && distance > maxRadius) {
                    continue;
                }
                float alpha = (star ? 1f : Easing.smooth(1f - Math.abs(distance - front) / wave)) * envelope
                        * pulseOpacity;
                if (alpha < 0.003f) {
                    continue;
                }
                float scale = star ? front : 1f;
                double x0 = originX + edges[e] * scale;
                double z0 = originZ + edges[e + 1] * scale;
                double x1 = originX + edges[e + 2] * scale;
                double z1 = originZ + edges[e + 3] * scale;
                double y = originY + (star ? 0.012 : edges[e + 4]);
                int base = Colors.scaleAlpha(shade, alpha);
                if (glow > 0f) {
                    for (int halo = 0; halo < 3; halo++) {
                        float width = thickness * (2f + 1.5f * halo);
                        int haloColor = Colors.scaleAlpha(base, glow * 0.065f / (halo + 1));
                        mesh.line(Mesh.Layer.ADDITIVE, Sprite.WHITE, x0, y, z0, x1, y, z1, width, width,
                                haloColor, haloColor);
                    }
                    int bloomColor = Colors.scaleAlpha(base, glow * 0.1f);
                    mesh.line(Mesh.Layer.ADDITIVE, Sprite.BAND, x0, y, z0, x1, y, z1, 6f * thickness, 6f * thickness,
                            bloomColor, bloomColor);
                }
                int core = Colors.whiten(base, 0.4f);
                mesh.line(Mesh.Layer.ADDITIVE, Sprite.WHITE, x0, y, z0, x1, y, z1, thickness, thickness, core, core);
            }
        }
    }

    /**
     * The six edges of a hexagram on a unit circle, as x0, z0, x1, z1, y, distance: two triangles joining every other
     * corner of a hexagon whose first corner points to -Z.
     */
    static List<float[]> hexagram() {
        float[] cornerX = new float[6];
        float[] cornerZ = new float[6];
        for (int i = 0; i < 6; i++) {
            double angle = i * Math.PI / 3 - Math.PI / 2;
            cornerX[i] = (float) Math.cos(angle);
            cornerZ[i] = (float) Math.sin(angle);
        }
        List<float[]> edges = new ArrayList<float[]>();
        for (int start = 0; start < 2; start++) {
            for (int side = 0; side < 3; side++) {
                int a = start + side * 2;
                int b = start + (side * 2 + 2) % 6;
                edges.add(new float[] {cornerX[a], cornerZ[a], cornerX[b], cornerZ[b], 0f, 0.5f});
            }
        }
        return edges;
    }

    /**
     * Finds the top surfaces near a landing and the edges around them: block outlines, and steps where a slab or
     * stair changes height inside a block. Edges come back relative to the source, with their midpoint distance.
     */
    static final class TerrainOutline {
        private static final int MAX_COLUMNS = 361;
        private static final int MAX_BOXES = 32;
        private static final int MAX_CELLS = 128;
        private static final int MAX_EDGES = 4096;
        private static final float LIFT = 0.012f;

        private TerrainOutline() {
        }

        static List<float[]> build(EffectWorld world, double sourceX, double sourceY, double sourceZ, float maxRadius) {
            List<int[]> columns = new ArrayList<int[]>();
            int reach = (int) Math.ceil(maxRadius) + 1;
            int baseX = (int) Math.floor(sourceX);
            int baseZ = (int) Math.floor(sourceZ);
            for (int dx = -reach; dx <= reach; dx++) {
                for (int dz = -reach; dz <= reach; dz++) {
                    int bx = baseX + dx;
                    int bz = baseZ + dz;
                    double nearestX = Math.max(bx, Math.min(bx + 1, sourceX)) - sourceX;
                    double nearestZ = Math.max(bz, Math.min(bz + 1, sourceZ)) - sourceZ;
                    if (nearestX * nearestX + nearestZ * nearestZ <= maxRadius * maxRadius) {
                        columns.add(new int[] {bx, bz});
                    }
                }
            }
            Collections.sort(columns, (a, b) -> Double.compare(centerDistanceSq(a, sourceX, sourceZ),
                    centerDistanceSq(b, sourceX, sourceZ)));
            List<float[]> edges = new ArrayList<float[]>();
            Set<String> seen = new HashSet<String>();
            List<double[]> boxes = new ArrayList<double[]>();
            int floorY = (int) Math.floor(sourceY);
            for (int c = 0; c < Math.min(MAX_COLUMNS, columns.size()) && edges.size() < MAX_EDGES; c++) {
                int bx = columns.get(c)[0];
                int bz = columns.get(c)[1];
                boxes.clear();
                for (int by = floorY - 3; by <= floorY + 3; by++) {
                    world.collisionBoxes(bx, by, bz, (x0, y0, z0, x1, y1, z1) ->
                            boxes.add(new double[] {x0, y0, z0, x1, y1, z1}));
                }
                if (boxes.isEmpty() || boxes.size() > MAX_BOXES) {
                    continue;
                }
                addColumnEdges(boxes, bx, bz, sourceX, sourceY, sourceZ, maxRadius, edges, seen);
            }
            return edges;
        }

        private static double centerDistanceSq(int[] column, double x, double z) {
            double dx = column[0] + 0.5 - x;
            double dz = column[1] + 0.5 - z;
            return dx * dx + dz * dz;
        }

        private static void addColumnEdges(List<double[]> boxes, int bx, int bz, double sourceX, double sourceY,
                                           double sourceZ, float maxRadius, List<float[]> edges, Set<String> seen) {
            double[] xs = splits(boxes, bx, 0, 3);
            double[] zs = splits(boxes, bz, 2, 5);
            int cellsX = xs.length - 1;
            int cellsZ = zs.length - 1;
            if (cellsX * cellsZ > MAX_CELLS) {
                return;
            }
            double[][] surface = new double[cellsX][cellsZ];
            for (int i = 0; i < cellsX; i++) {
                for (int j = 0; j < cellsZ; j++) {
                    surface[i][j] = surfaceAt(boxes, (xs[i] + xs[i + 1]) * 0.5, (zs[j] + zs[j + 1]) * 0.5, sourceY);
                }
            }
            for (int i = 0; i < cellsX; i++) {
                for (int j = 0; j < cellsZ; j++) {
                    double h = surface[i][j];
                    if (Double.isNaN(h)) {
                        continue;
                    }
                    edge(h, i == 0 ? Double.NaN : surface[i - 1][j], xs[i], zs[j], xs[i], zs[j + 1],
                            sourceX, sourceY, sourceZ, maxRadius, edges, seen);
                    edge(h, i == cellsX - 1 ? Double.NaN : surface[i + 1][j], xs[i + 1], zs[j], xs[i + 1], zs[j + 1],
                            sourceX, sourceY, sourceZ, maxRadius, edges, seen);
                    edge(h, j == 0 ? Double.NaN : surface[i][j - 1], xs[i], zs[j], xs[i + 1], zs[j],
                            sourceX, sourceY, sourceZ, maxRadius, edges, seen);
                    edge(h, j == cellsZ - 1 ? Double.NaN : surface[i][j + 1], xs[i], zs[j + 1], xs[i + 1], zs[j + 1],
                            sourceX, sourceY, sourceZ, maxRadius, edges, seen);
                }
            }
        }

        /** The block's edges and every box edge inside it along one axis, sorted and without repeats. */
        private static double[] splits(List<double[]> boxes, int block, int minIndex, int maxIndex) {
            List<Double> values = new ArrayList<Double>();
            values.add((double) block);
            values.add(block + 1.0);
            for (double[] box : boxes) {
                values.add(Math.max(block, Math.min(block + 1, box[minIndex])));
                values.add(Math.max(block, Math.min(block + 1, box[maxIndex])));
            }
            Collections.sort(values);
            List<Double> unique = new ArrayList<Double>();
            for (Double value : values) {
                if (unique.isEmpty() || value - unique.get(unique.size() - 1) > 1e-6) {
                    unique.add(value);
                }
            }
            double[] result = new double[unique.size()];
            for (int i = 0; i < result.length; i++) {
                result[i] = unique.get(i);
            }
            return result;
        }

        /**
         * The top of the box stack under a point that lies closest to the source height: stacks merge boxes that
         * touch, and only tops from 1.5 below to 1.05 above the feet count.
         */
        private static double surfaceAt(List<double[]> boxes, double x, double z, double sourceY) {
            List<double[]> covering = new ArrayList<double[]>();
            for (double[] box : boxes) {
                if (x >= box[0] && x < box[3] && z >= box[2] && z < box[5]) {
                    covering.add(box);
                }
            }
            Collections.sort(covering, (a, b) -> Double.compare(a[1], b[1]));
            double best = Double.NaN;
            int i = 0;
            while (i < covering.size()) {
                double bottom = covering.get(i)[1];
                double top = covering.get(i)[4];
                i++;
                while (i < covering.size() && covering.get(i)[1] <= top + 0.001) {
                    top = Math.max(top, covering.get(i)[4]);
                    i++;
                }
                boolean inRange = top >= sourceY - 1.5 && top <= sourceY + 1.05;
                boolean above = bottom > sourceY + 0.05 && top > sourceY + 0.05;
                if (inRange && !above && (Double.isNaN(best) || Math.abs(top - sourceY) < Math.abs(best - sourceY))) {
                    best = top;
                }
            }
            return best;
        }

        private static void edge(double height, double neighbour, double x0, double z0, double x1, double z1,
                                 double sourceX, double sourceY, double sourceZ, float maxRadius,
                                 List<float[]> edges, Set<String> seen) {
            if (!Double.isNaN(neighbour) && Math.abs(neighbour - height) < 0.001) {
                return;
            }
            double midX = (x0 + x1) * 0.5 - sourceX;
            double midZ = (z0 + z1) * 0.5 - sourceZ;
            double distance = Math.sqrt(midX * midX + midZ * midZ);
            if (distance > maxRadius || edges.size() >= MAX_EDGES) {
                return;
            }
            String key = Math.round(x0 * 1024) + ":" + Math.round(z0 * 1024) + ":" + Math.round(x1 * 1024) + ":"
                    + Math.round(z1 * 1024) + ":" + Math.round(height * 1024);
            if (seen.add(key)) {
                edges.add(new float[] {(float) (x0 - sourceX), (float) (z0 - sourceZ), (float) (x1 - sourceX),
                        (float) (z1 - sourceZ), (float) (height + LIFT - sourceY), (float) distance});
            }
        }
    }
}
