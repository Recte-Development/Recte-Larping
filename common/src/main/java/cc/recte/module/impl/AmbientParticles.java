package cc.recte.module.impl;

import cc.recte.module.impl.effect.AlphaCurve;
import cc.recte.module.impl.effect.Colors;
import cc.recte.module.impl.effect.EffectFrame;
import cc.recte.module.impl.effect.EffectModule;
import cc.recte.module.impl.effect.EffectWorld;
import cc.recte.module.impl.effect.Easing;
import cc.recte.module.impl.effect.Mesh;
import cc.recte.module.impl.effect.Particle;
import cc.recte.module.impl.effect.ParticlePool;
import cc.recte.module.impl.effect.PlayerState;
import cc.recte.module.impl.effect.SizeCurve;
import cc.recte.module.impl.effect.Splines;
import cc.recte.module.impl.effect.Sprite;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ColorSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;

import java.util.Random;

/** Sparkles that float up and down around the camera, and small comets with glowing tails. */
public final class AmbientParticles extends EffectModule {
    private static final int MAX_COMETS = 32;
    private static final int TRAIL_CAPACITY = 64;
    private static final int TRAIL_SUBDIVISIONS = 4;

    private final ModeSetting style = add(new ModeSetting("Style", "Flying world ambience", "Both",
            "Both", "Sparkles", "Comets"));
    private final NumberSetting radius = add(new NumberSetting("Radius", "Spawn region in blocks", 12, 4, 32, 1));
    private final NumberSetting height = add(new NumberSetting("Height", "Spawn region height in blocks",
            10, 2, 24, 1));
    private final NumberSetting size = add(new NumberSetting("Size", "Sparkle radius in blocks",
            0.05, 0.015, 0.15, 0.005));
    private final NumberSetting density = add(new NumberSetting("Density",
            "Sparkles per second; fills the region on enable", 160, 0, 512, 1));
    private final NumberSetting lifetime = add(new NumberSetting("Lifetime", "Sparkle lifetime in seconds",
            5, 1, 8, 0.25));
    private final NumberSetting speed = add(new NumberSetting("Speed", "Motion multiplier; zero freezes flight",
            1.5, 0, 6, 0.1));
    private final NumberSetting verticalTravel = add(new NumberSetting("Vertical Travel",
            "Peak-to-peak rise and fall in blocks", 3, 0, 8, 0.25));
    private final NumberSetting sidewaysTravel = add(new NumberSetting("Sideways Travel",
            "Peak-to-peak sideways motion in blocks", 2.5, 0, 8, 0.25));
    private final NumberSetting motionPeriod = add(new NumberSetting("Motion Period",
            "Seconds per rise and fall at Speed 1", 5, 1, 12, 0.25));
    private final NumberSetting cometCount = add(new NumberSetting("Comet Count",
            "Maximum simultaneous flying comets", 12, 0, 32, 1));
    private final NumberSetting trailLength = add(new NumberSetting("Trail Length", "Comet history in seconds",
            0.8, 0.2, 2, 0.1));
    private final NumberSetting trailWidth = add(new NumberSetting("Trail Width", "Comet ribbon width in blocks",
            0.025, 0.01, 0.08, 0.005));
    private final BooleanSetting themeColors = add(new BooleanSetting("Theme Colors",
            "Use the current theme palette", true));
    private final ColorSetting color = add(new ColorSetting("Color", "Sparkles and comet heads", 0xFFE8D9FF));
    private final ColorSetting tailColor = add(new ColorSetting("Tail Color", "Custom comet tails and sparkle fade",
            0xFF9854EA));
    private final NumberSetting opacity = add(new NumberSetting("Opacity", "Ambient effect strength",
            0.7, 0.1, 1, 0.05));
    private final BooleanSetting bloom = add(new BooleanSetting("Bloom", "Shared world glow", true));
    private final NumberSetting maximum = add(new NumberSetting("Maximum Particles",
            "Hard ambient sprite limit, independent of combat", 1536, 128, 2048, 64));

    private final Random random = new Random();
    private final ParticlePool pool = new ParticlePool(2048);
    private final Comet[] comets = new Comet[MAX_COMETS];
    private final double[] splinePoint = new double[3];
    private boolean resetPending = true;
    private boolean cameraKnown;
    private double cameraX, cameraY, cameraZ;
    private double tickCameraX, tickCameraY, tickCameraZ;
    private int ticks;
    private float spawnCarry;

    public AmbientParticles() {
        super("Ambient Particles", "Puts sparkles and comets around you");
        for (int i = 0; i < comets.length; i++) {
            comets[i] = new Comet();
        }
        density.visibleWhen(() -> !style.is("Comets"));
        lifetime.visibleWhen(() -> !style.is("Comets"));
        motionPeriod.visibleWhen(() -> verticalTravel.get() > 0 || sidewaysTravel.get() > 0);
        cometCount.visibleWhen(() -> !style.is("Sparkles"));
        trailLength.visibleWhen(() -> !style.is("Sparkles"));
        trailWidth.visibleWhen(() -> !style.is("Sparkles"));
        color.visibleWhen(() -> !themeColors.isOn());
        tailColor.visibleWhen(() -> !themeColors.isOn());
        Runnable reset = () -> resetPending = true;
        style.onChange(reset);
        radius.onChange(reset);
        height.onChange(reset);
        cometCount.onChange(reset);
        maximum.onChange(reset);
        verticalTravel.onChange(reset);
        sidewaysTravel.onChange(reset);
        motionPeriod.onChange(reset);
    }

    @Override
    public void clear() {
        pool.clear();
        for (Comet comet : comets) {
            comet.clear();
        }
        resetPending = true;
    }

    @Override
    public void tick(EffectWorld world) {
        PlayerState player = world.player();
        double camX = cameraKnown ? cameraX : player.x;
        double camY = cameraKnown ? cameraY : player.y + player.eyeHeight;
        double camZ = cameraKnown ? cameraZ : player.z;
        double movedX = camX - tickCameraX;
        double movedY = camY - tickCameraY;
        double movedZ = camZ - tickCameraZ;
        if (movedX * movedX + movedY * movedY + movedZ * movedZ > 64 * 64) {
            resetPending = true;
        }
        tickCameraX = camX;
        tickCameraY = camY;
        tickCameraZ = camZ;
        boolean firstTick = resetPending;
        if (resetPending) {
            clear();
            resetPending = false;
            spawnCarry = 0f;
        }
        ticks++;
        boolean sparkles = !style.is("Comets");
        int slots = style.is("Sparkles") ? 0 : cometCount.intValue();
        int poolCap = maximum.intValue() - slots;
        float motion = speed.floatValue();
        pool.tick(motion);
        int trailTicks = Math.round(trailLength.floatValue() * 20f);
        for (Comet comet : comets) {
            comet.dropOlderThan(ticks - trailTicks);
        }
        if (sparkles) {
            int budget = poolCap - 3 * slots;
            spawnCarry += density.floatValue() * ParticlePool.TICK_SECONDS;
            int count = (int) spawnCarry;
            spawnCarry -= count;
            if (firstTick) {
                count += (int) Math.min(budget, density.floatValue() * lifetime.floatValue() * 0.825f);
            }
            count = Math.min(count, Math.max(0, budget - pool.size()));
            for (int i = 0; i < count; i++) {
                spawnSparkle((ticks + i) % 3 == 0);
            }
        }
        for (int slot = 0; slot < MAX_COMETS; slot++) {
            if (slot < slots) {
                tickComet(comets[slot], motion);
            } else {
                comets[slot].clear();
            }
        }
    }

    private void spawnSparkle(boolean star) {
        Particle p = pool.spawn();
        if (p == null) {
            return;
        }
        float op = opacity.floatValue();
        int fadeColor = Colors.withAlpha(tail(), 0.35f * op);
        p.life = (0.65f + 0.35f * random.nextFloat()) * lifetime.floatValue();
        p.halfSize = (0.6f + 0.4f * random.nextFloat()) * size.floatValue();
        p.rotation = random.nextFloat() * (float) (Math.PI * 2);
        p.spin = (random.nextFloat() * 2f - 1f) * 3f;
        p.sprite = star ? Sprite.STAR : Sprite.GLOW;
        p.startColor = Colors.lerp(Colors.withAlpha(main(), op), fadeColor, 0.35f * random.nextFloat());
        p.endColor = fadeColor;
        p.alphaCurve = AlphaCurve.FADE_IN_OUT;
        p.sizeCurve = SizeCurve.PULSE;
        p.bloom = bloom.isOn();
        applyWobble(p);
        double angle = random.nextDouble() * Math.PI * 2;
        double distance = radius.get() * Math.sqrt(0.04 + 0.96 * random.nextDouble());
        p.start(tickCameraX + Math.cos(angle) * distance,
                tickCameraY + (random.nextDouble() - 0.5) * height.get(),
                tickCameraZ + Math.sin(angle) * distance);
    }

    private void applyWobble(Particle p) {
        p.wobblePhase = random.nextFloat() * (float) (Math.PI * 2);
        p.wobbleRate = (float) (Math.PI * 2) / motionPeriod.floatValue();
        p.wobbleSide = sidewaysTravel.floatValue() * 0.5f;
        p.wobbleUp = verticalTravel.floatValue() * 0.5f;
    }

    private void tickComet(Comet comet, float motion) {
        float r = radius.floatValue();
        float h = height.floatValue();
        if (comet.active) {
            comet.prevX = comet.x;
            comet.prevY = comet.y;
            comet.prevZ = comet.z;
        }
        if (!comet.active || horizontalDistance(comet) > 1.4f * r
                || Math.abs(comet.anchorY - tickCameraY) > 0.7f * h || comet.age > 12f) {
            comet.clear();
            comet.active = true;
            double angle = random.nextDouble() * Math.PI * 2;
            double distance = r * Math.sqrt(0.04 + 0.96 * random.nextDouble());
            comet.anchorX = tickCameraX + Math.cos(angle) * distance;
            comet.anchorY = tickCameraY + (random.nextDouble() - 0.5) * h;
            comet.anchorZ = tickCameraZ + Math.sin(angle) * distance;
            double heading = random.nextDouble() * Math.PI * 2;
            comet.dirX = (float) Math.cos(heading);
            comet.dirY = (random.nextFloat() - 0.5f) * 0.4f;
            comet.dirZ = (float) Math.sin(heading);
            comet.phase = random.nextFloat() * (float) (Math.PI * 2);
        }
        comet.ticks++;
        if (motion > 0f) {
            comet.age += ParticlePool.TICK_SECONDS;
        }
        comet.phase += ParticlePool.TICK_SECONDS * motion * (float) (Math.PI * 2) / motionPeriod.floatValue();
        comet.anchorX += comet.dirX * 0.01 * motion;
        comet.anchorY += comet.dirY * 0.01 * motion;
        comet.anchorZ += comet.dirZ * 0.01 * motion;
        float side = sidewaysTravel.floatValue() * 0.5f;
        float up = verticalTravel.floatValue() * 0.5f;
        comet.x = comet.anchorX + Math.sin(0.83f * comet.phase) * side;
        comet.y = comet.anchorY + Math.sin(comet.phase) * up;
        comet.z = comet.anchorZ + Math.cos(0.67f * comet.phase) * side;
        if (comet.ticks == 1) {
            comet.prevX = comet.x;
            comet.prevY = comet.y;
            comet.prevZ = comet.z;
        }
        float horizontal = horizontalDistance(comet);
        float vertical = (float) Math.abs(comet.anchorY - tickCameraY);
        comet.fade = Easing.smooth(comet.ticks * ParticlePool.TICK_SECONDS / 0.15f)
                * Easing.smooth((12f - comet.age) / 0.35f)
                * Easing.smooth((1.4f * r - horizontal) / (0.15f * r))
                * Easing.smooth((0.7f * h - vertical) / (0.1f * h));
        float op = opacity.floatValue();
        comet.push(ticks, Colors.withAlpha(main(), op * comet.fade), Colors.withAlpha(tail(), 0.3f * op * comet.fade));
        Particle head = pool.spawn();
        if (head != null) {
            int fadeColor = Colors.withAlpha(tail(), 0.35f * op * comet.fade);
            head.life = 0.15f;
            head.halfSize = 1.6f * size.floatValue();
            head.startColor = Colors.lerp(Colors.withAlpha(main(), op * comet.fade), fadeColor,
                    0.35f * random.nextFloat());
            head.endColor = fadeColor;
            head.alphaCurve = AlphaCurve.LINEAR;
            head.sizeCurve = SizeCurve.SHRINK;
            head.bloom = bloom.isOn();
            head.start(comet.x, comet.y, comet.z);
        }
    }

    private float horizontalDistance(Comet comet) {
        double dx = comet.anchorX - tickCameraX;
        double dz = comet.anchorZ - tickCameraZ;
        return (float) Math.sqrt(dx * dx + dz * dz);
    }

    @Override
    public void render(EffectFrame frame, Mesh mesh) {
        cameraX = frame.cameraX;
        cameraY = frame.cameraY;
        cameraZ = frame.cameraZ;
        cameraKnown = true;
        pool.render(frame, mesh, 2f * radius.floatValue() + height.floatValue() + 8f);
        float op = opacity.floatValue();
        for (Comet comet : comets) {
            if (!comet.active) {
                continue;
            }
            drawTail(frame, mesh, comet);
            double x = comet.prevX + (comet.x - comet.prevX) * frame.partialTicks;
            double y = comet.prevY + (comet.y - comet.prevY) * frame.partialTicks;
            double z = comet.prevZ + (comet.z - comet.prevZ) * frame.partialTicks;
            if (frame.distanceSq(x, y, z) > 64 * 64) {
                continue;
            }
            int core = Colors.whiten(Colors.withAlpha(main(), op * comet.fade), 0.7f);
            float coreSize = 0.65f * size.floatValue();
            mesh.sprite(Mesh.Layer.ADDITIVE, Sprite.DISC, x, y, z, coreSize, 0f, core);
            if (bloom.isOn()) {
                mesh.sprite(Mesh.Layer.ADDITIVE, Sprite.BLOOM, x, y, z, coreSize * 3f, 0f,
                        Colors.scaleAlpha(core, 0.35f));
            }
        }
    }

    /**
     * The tail runs through the comet's recent positions on a centripetal spline, fading and thinning with age
     * and tapering over its oldest 18%, drawn as a glow line of three layers.
     */
    private void drawTail(EffectFrame frame, Mesh mesh, Comet comet) {
        int count = comet.length;
        if (count < 2) {
            return;
        }
        float pt = frame.partialTicks;
        float window = trailLength.floatValue() * 20f;
        float width = trailWidth.floatValue();
        float time = (float) frame.time;
        int newest = count - 1;
        boolean growing = comet.tick(newest) == ticks;
        double[] xs = comet.scratchX;
        double[] ys = comet.scratchY;
        double[] zs = comet.scratchZ;
        for (int i = 0; i < count; i++) {
            xs[i] = comet.x(i);
            ys[i] = comet.y(i);
            zs[i] = comet.z(i);
        }
        if (growing) {
            xs[newest] = xs[newest - 1] + (xs[newest] - xs[newest - 1]) * pt;
            ys[newest] = ys[newest - 1] + (ys[newest] - ys[newest - 1]) * pt;
            zs[newest] = zs[newest - 1] + (zs[newest] - zs[newest - 1]) * pt;
        }
        int built = 0;
        double length = 0;
        double lastX = 0;
        double lastY = 0;
        double lastZ = 0;
        for (int i = 0; i < newest; i++) {
            int a = Math.max(0, i - 1);
            int d = Math.min(newest, i + 2);
            for (int step = (i == 0 ? 0 : 1); step <= TRAIL_SUBDIVISIONS; step++) {
                double u = (double) step / TRAIL_SUBDIVISIONS;
                double x0 = i == 0 ? 2 * xs[0] - xs[1] : xs[a];
                double y0 = i == 0 ? 2 * ys[0] - ys[1] : ys[a];
                double z0 = i == 0 ? 2 * zs[0] - zs[1] : zs[a];
                double x3 = i + 2 > newest ? 2 * xs[newest] - xs[newest - 1] : xs[d];
                double y3 = i + 2 > newest ? 2 * ys[newest] - ys[newest - 1] : ys[d];
                double z3 = i + 2 > newest ? 2 * zs[newest] - zs[newest - 1] : zs[d];
                Splines.centripetal(x0, y0, z0, xs[i], ys[i], zs[i], xs[i + 1], ys[i + 1], zs[i + 1],
                        x3, y3, z3, u, splinePoint);
                double x = splinePoint[0];
                double y = splinePoint[1];
                double z = splinePoint[2];
                if (built > 0) {
                    length += Math.sqrt((x - lastX) * (x - lastX) + (y - lastY) * (y - lastY) + (z - lastZ) * (z - lastZ));
                }
                float age = ticks + pt - (comet.tick(i) + (comet.tick(i + 1) - comet.tick(i)) * (float) u);
                float fresh = Easing.clamp01(1f - age / window);
                comet.builtFresh[built] = fresh;
                comet.builtX[built] = x;
                comet.builtY[built] = y;
                comet.builtZ[built] = z;
                comet.builtLength[built] = length;
                int head = Colors.lerp(comet.headColor(i), comet.headColor(i + 1), (float) u);
                int tail = Colors.lerp(comet.tailColor(i), comet.tailColor(i + 1), (float) u);
                comet.builtColor[built] = Colors.lerp(tail, head, fresh);
                lastX = x;
                lastY = y;
                lastZ = z;
                built++;
            }
        }
        float taper = (float) (0.18 * length);
        for (int i = 0; i < built; i++) {
            double x = comet.builtX[i];
            double y = comet.builtY[i];
            double z = comet.builtZ[i];
            if (frame.distanceSq(x, y, z) > 64 * 64) {
                continue;
            }
            float fresh = comet.builtFresh[i];
            float cubed = fresh * fresh * fresh;
            float shimmer = 1f + 0.075f * (float) Math.sin(7 * x + 3 * y + 5 * z - 1.7 * time);
            float w = width * 1.4f * cubed * shimmer * (1f + 0.3f * fresh);
            float alpha = cubed;
            if (taper > 0f && comet.builtLength[i] < taper) {
                float k = i == 0 ? 0f : Easing.smooth((float) (comet.builtLength[i] / taper));
                w *= k;
                alpha *= k;
            }
            mesh.ribbonPoint(x, y, z, w, Colors.scaleAlpha(comet.builtColor[i], alpha));
        }
        mesh.ribbonDraw(Mesh.Layer.ADDITIVE, Sprite.WHITE, 2.5f, 0.07f, 0f);
        mesh.ribbonDraw(Mesh.Layer.ADDITIVE, Sprite.WHITE, 1.25f, 0.3f, 0f);
        mesh.ribbonDraw(Mesh.Layer.ADDITIVE, Sprite.WHITE, 0.23f, 1f, 0.48f);
        mesh.ribbonClear();
    }

    private int main() {
        return themeColors.isOn() ? Colors.THEME_PRIMARY : color.argb();
    }

    private int tail() {
        return themeColors.isOn() ? Colors.THEME_SECONDARY : tailColor.argb();
    }

    /** A wandering comet and the ring of positions its tail is drawn through, oldest first. */
    private static final class Comet {
        boolean active;
        double anchorX, anchorY, anchorZ;
        float dirX, dirY, dirZ;
        float phase;
        float age;
        int ticks;
        float fade;
        double x, y, z;
        double prevX, prevY, prevZ;

        private final double[] pointX = new double[TRAIL_CAPACITY];
        private final double[] pointY = new double[TRAIL_CAPACITY];
        private final double[] pointZ = new double[TRAIL_CAPACITY];
        private final int[] pointTick = new int[TRAIL_CAPACITY];
        private final int[] pointHead = new int[TRAIL_CAPACITY];
        private final int[] pointTail = new int[TRAIL_CAPACITY];
        private int first;
        int length;

        final double[] scratchX = new double[TRAIL_CAPACITY];
        final double[] scratchY = new double[TRAIL_CAPACITY];
        final double[] scratchZ = new double[TRAIL_CAPACITY];
        private static final int BUILT = (TRAIL_CAPACITY - 1) * TRAIL_SUBDIVISIONS + 1;
        final double[] builtX = new double[BUILT];
        final double[] builtY = new double[BUILT];
        final double[] builtZ = new double[BUILT];
        final double[] builtLength = new double[BUILT];
        final float[] builtFresh = new float[BUILT];
        final int[] builtColor = new int[BUILT];

        void clear() {
            active = false;
            age = 0f;
            ticks = 0;
            fade = 0f;
            length = 0;
            first = 0;
        }

        /** Adds the current position, skipping tiny moves and starting over after an 8-block jump. */
        void push(int tick, int head, int tail) {
            if (length > 0) {
                int last = slot(length - 1);
                double dx = x - pointX[last];
                double dy = y - pointY[last];
                double dz = z - pointZ[last];
                double distanceSq = dx * dx + dy * dy + dz * dz;
                if (distanceSq < 0.02 * 0.02) {
                    return;
                }
                if (distanceSq > 64) {
                    length = 0;
                }
            }
            if (length == TRAIL_CAPACITY) {
                first = (first + 1) % TRAIL_CAPACITY;
                length--;
            }
            int slot = slot(length);
            pointX[slot] = x;
            pointY[slot] = y;
            pointZ[slot] = z;
            pointTick[slot] = tick;
            pointHead[slot] = head;
            pointTail[slot] = tail;
            length++;
        }

        void dropOlderThan(int tick) {
            while (length > 0 && pointTick[first] < tick) {
                first = (first + 1) % TRAIL_CAPACITY;
                length--;
            }
        }

        double x(int i) {
            return pointX[slot(i)];
        }

        double y(int i) {
            return pointY[slot(i)];
        }

        double z(int i) {
            return pointZ[slot(i)];
        }

        int tick(int i) {
            return pointTick[slot(i)];
        }

        int headColor(int i) {
            return pointHead[slot(i)];
        }

        int tailColor(int i) {
            return pointTail[slot(i)];
        }

        private int slot(int i) {
            return (first + i) % TRAIL_CAPACITY;
        }
    }
}
