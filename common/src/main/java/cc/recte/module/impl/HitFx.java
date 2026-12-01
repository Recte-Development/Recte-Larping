package cc.recte.module.impl;

import cc.recte.module.impl.effect.AlphaCurve;
import cc.recte.module.impl.effect.Colors;
import cc.recte.module.impl.effect.EffectFrame;
import cc.recte.module.impl.effect.EffectModule;
import cc.recte.module.impl.effect.EffectWorld;
import cc.recte.module.impl.effect.Effects;
import cc.recte.module.impl.effect.HitEvent;
import cc.recte.module.impl.effect.HitParticles;
import cc.recte.module.impl.effect.Mesh;
import cc.recte.module.impl.effect.PlayerState;
import cc.recte.module.impl.effect.SizeCurve;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ColorSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;

import java.util.Locale;
import java.util.Random;

/**
 * Bursts of particles and impact rings where you hit living things, with an optional screen pulse and hurt tint.
 * While on, it also stands in for vanilla's hit particles (see {@link #replacesVanillaParticles}).
 */
public final class HitFx extends EffectModule {
    /** Seconds the screen impact takes to fade. */
    private static final double IMPACT_SECONDS = 0.24;

    private final ModeSetting preset = add(new ModeSetting("Preset",
            "Choose a complete impact style; its behavior is explained below", "Clean",
            "Clean", "Energy", "Spark", "Petal", "Heavy", "Cash", "Bloom"));
    private final BooleanSetting particles = add(new BooleanSetting("Particles", "Emit particles", true));
    private final ModeSetting particleType = add(new ModeSetting("Particle Type",
            "Accent shape for Clean; the other presets choose their own shapes", "Star",
            "Spark", "Glow", "Circle", "Star", "Triangle", "Streak", "Textured"));
    private final NumberSetting amount = add(new NumberSetting("Amount",
            "Burst density: higher values emit more particles in every layer", 18, 1, 100, 1));
    private final NumberSetting size = add(new NumberSetting("Size", "World-space particle size", 0.08, 0.02, 0.3, 0.01));
    private final NumberSetting lifetime = add(new NumberSetting("Lifetime", "Seconds", 0.8, 0.2, 4, 0.1));
    private final BooleanSetting hitTrails = add(new BooleanSetting("Hit Trails", "Additional streaks on impact", true));
    private final NumberSetting bloomCount = add(new NumberSetting("Bloom Count", "Soft sprites per impact",
            15, 3, 30, 1));
    private final NumberSetting bloomSize = add(new NumberSetting("Bloom Size", "Full sprite width in blocks",
            0.25, 0.05, 0.5, 0.01));
    private final NumberSetting bloomLifetime = add(new NumberSetting("Bloom Lifetime",
            "Seconds before the sprites expire", 1.5, 0.5, 3, 0.1));
    private final BooleanSetting hitRings = add(new BooleanSetting("Hit Rings",
            "Expanding surface or airborne impact rings", true));
    private final NumberSetting ringSize = add(new NumberSetting("Ring Size", "Final radius", 0.8, 0.2, 2, 0.1));
    private final NumberSetting ringSpeed = add(new NumberSetting("Ring Speed", "Expansion multiplier", 1, 0.5, 3, 0.1));
    private final BooleanSetting themeColors = add(new BooleanSetting("Theme Colors", "Use the current theme palette",
            true));
    private final ColorSetting color = add(new ColorSetting("Color", "Start color", Colors.THEME_PRIMARY));
    private final ColorSetting gradient = add(new ColorSetting("Gradient", "End color", Colors.THEME_SECONDARY));
    private final BooleanSetting bloom = add(new BooleanSetting("Bloom", "Submit glow mask", true));
    private final BooleanSetting bloomColorAnimation = add(new BooleanSetting("Bloom Color Animation",
            "Cycle each sprite through rainbow colors", false));
    private final NumberSetting ringThickness = add(new NumberSetting("Ring Thickness", "Shockwave width",
            0.045, 0.01, 0.2, 0.005));
    private final NumberSetting ringFade = add(new NumberSetting("Ring Fade", "Ring lifetime in seconds",
            0.7, 0.2, 3, 0.1));
    private final NumberSetting bloomSpread = add(new NumberSetting("Bloom Spread", "Initial travel in blocks per tick",
            0.08, 0.02, 0.15, 0.01));
    private final NumberSetting bloomGravity = add(new NumberSetting("Bloom Gravity", "Downward acceleration per tick",
            0.015, 0.005, 0.03, 0.001));
    private final NumberSetting bloomFadeSpeed = add(new NumberSetting("Bloom Fade Speed", "Higher values fade faster",
            1, 0.3, 2, 0.1));
    private final BooleanSetting screenImpact = add(new BooleanSetting("Screen Impact",
            "Brief subtle exposure and edge pulse", false));
    private final BooleanSetting entityHitColor = add(new BooleanSetting("Entity Hit Color", "Tint hurt entity models",
            false));
    private final NumberSetting maximum = add(new NumberSetting("Maximum",
            "HitFX particle limit; raise only if repeated bursts reach the limit", 1000, 100, 2000, 100));
    private final NumberSetting distance = add(new NumberSetting("Distance", "Render distance", 64, 8, 128, 8));

    private final Random random = new Random();
    private final HitParticles field = new HitParticles(random);
    private final HitParticles.Burst burst = new HitParticles.Burst();
    private final double[] hit = new double[6];
    private final Surface surface = new Surface();
    private int ticks;
    private int lastHurtTime;
    private int impactTick = Integer.MIN_VALUE;
    private int impactColor;

    public HitFx() {
        super("HitFX", "Adds particles and rings when you hit something");
        ringSize.visibleWhen(hitRings::isOn);
        ringSpeed.visibleWhen(hitRings::isOn);
        ringFade.visibleWhen(hitRings::isOn);
        ringThickness.visibleWhen(hitRings::isOn);
        particleType.visibleWhen(() -> particles.isOn() && preset.is("Clean"));
        amount.visibleWhen(() -> particles.isOn() && !preset.is("Bloom"));
        size.visibleWhen(() -> particles.isOn() && !preset.is("Bloom"));
        lifetime.visibleWhen(() -> particles.isOn() && !preset.is("Bloom"));
        hitTrails.visibleWhen(() -> particles.isOn() && !preset.is("Bloom"));
        bloomCount.visibleWhen(() -> particles.isOn() && preset.is("Bloom"));
        bloomSize.visibleWhen(() -> particles.isOn() && preset.is("Bloom"));
        bloomLifetime.visibleWhen(() -> particles.isOn() && preset.is("Bloom"));
        bloomSpread.visibleWhen(() -> particles.isOn() && preset.is("Bloom"));
        bloomGravity.visibleWhen(() -> particles.isOn() && preset.is("Bloom"));
        bloomFadeSpeed.visibleWhen(() -> particles.isOn() && preset.is("Bloom"));
        bloomColorAnimation.visibleWhen(() -> !themeColors.isOn() && particles.isOn() && preset.is("Bloom"));
        color.visibleWhen(() -> !themeColors.isOn());
        gradient.visibleWhen(() -> !themeColors.isOn()
                && (hitRings.isOn() || particles.isOn() && !preset.is("Bloom")));
    }

    /** The color hurt entity models take, or 0 while HitFX does not tint them. */
    public static int hurtTint() {
        HitFx fx = Effects.find(HitFx.class);
        return fx != null && fx.isEnabled() && fx.entityHitColor.isOn() ? fx.primary() : 0;
    }

    /** While on, vanilla's crit, smoke, damage and sweep particles are not spawned. */
    public static boolean replacesVanillaParticles() {
        HitFx fx = Effects.find(HitFx.class);
        return fx != null && fx.isEnabled();
    }

    @Override
    public String status() {
        String name = preset.get();
        if (name.equals("Bloom")) {
            return "Bloom: soft glowing sprites with tumbling drift, gravity and a smooth fade. "
                    + "Choose a fixed color or animated rainbow.";
        } else if (name.equals("Energy")) {
            return "Energy: bright energy flares, drifting light and a delayed second ring.";
        } else if (name.equals("Spark")) {
            return "Spark: a dense spray of narrow sparks and streaks that slow and fade around the hit.";
        } else if (name.equals("Petal")) {
            return "Petal: a cloud of gently turning petals with light sparks and a soft glow.";
        } else if (name.equals("Cash")) {
            return "Cash: tumbling $100 bills with printed fronts and backs, curved paper and a gentle falling flutter.";
        } else if (name.equals("Heavy")) {
            return "Heavy: chunky tumbling shards, stronger outward motion and a delayed second ring.";
        }
        return "Clean: a full, balanced burst of colorful accents with light sparks. "
                + "Particle Type changes its accent shape.";
    }

    @Override
    public void clear() {
        field.clear();
        impactTick = Integer.MIN_VALUE;
    }

    @Override
    public void tick(EffectWorld world) {
        ticks++;
        PlayerState player = world.player();
        for (HitEvent target : world.hits()) {
            sample(world, target, player.x, player.y + player.eyeHeight, player.z, look(player));
            spawnBurst(target.centerX(), target.minY, target.centerZ(), target.width(), target.height());
        }
        // Bloom also blooms on you when you are hurt.
        if (preset.is("Bloom") && player.hurtTime > lastHurtTime && player.alive) {
            double half = player.width * 0.5;
            HitEvent self = new HitEvent(player.entityId, true, player.x - half, player.y, player.z - half,
                    player.x + half, player.y + player.height, player.z + half);
            sample(world, self, self.centerX(), self.centerY(), self.centerZ(), new double[] {0, 0, 1});
            spawnBurst(player.x, player.y, player.z, player.width, player.height);
        }
        lastHurtTime = player.hurtTime;
        field.tick(world);
    }

    private static double[] look(PlayerState player) {
        double yaw = Math.toRadians(player.yaw);
        double pitch = Math.toRadians(player.pitch);
        return new double[] {-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch)};
    }

    /**
     * Where the hit lands: the point the eye's ray enters the target's box (or the nearest point of the box), the
     * direction out of the box there, and a ring on the ground under the target if there is a floor within four
     * blocks, otherwise just off the hit point.
     */
    private void sample(EffectWorld world, HitEvent target, double eyeX, double eyeY, double eyeZ, double[] look) {
        double cx = target.centerX();
        double cy = target.centerY();
        double cz = target.centerZ();
        double lx = look[0];
        double ly = look[1];
        double lz = look[2];
        double lengthSq = lx * lx + ly * ly + lz * lz;
        if (lengthSq < 1e-8) {
            lx = cx - eyeX;
            ly = cy - eyeY;
            lz = cz - eyeZ;
            lengthSq = lx * lx + ly * ly + lz * lz;
        }
        double length = Math.sqrt(lengthSq);
        double[] entry = clip(target, eyeX, eyeY, eyeZ, lx / length * 64, ly / length * 64, lz / length * 64);
        double px = entry != null ? entry[0] : clamp(eyeX, target.minX, target.maxX);
        double py = entry != null ? entry[1] : clamp(eyeY, target.minY, target.maxY);
        double pz = entry != null ? entry[2] : clamp(eyeZ, target.minZ, target.maxZ);
        double nx = px - cx;
        double ny = py - cy;
        double nz = pz - cz;
        double n = Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (n < 1e-4) {
            nx = 0;
            ny = 1;
            nz = 0;
        } else {
            nx /= n;
            ny /= n;
            nz /= n;
        }
        surface.x = px + nx * 0.025;
        surface.y = py + ny * 0.025;
        surface.z = pz + nz * 0.025;
        surface.normalX = nx;
        surface.normalY = ny;
        surface.normalZ = nz;
        if (world.raycast(cx, target.minY + 0.25, cz, cx, target.minY - 4, cz, hit) && hit[4] > 0.5) {
            surface.ringX = hit[0] + hit[3] * 0.035;
            surface.ringY = hit[1] + hit[4] * 0.035;
            surface.ringZ = hit[2] + hit[5] * 0.035;
            surface.ringNormalX = hit[3];
            surface.ringNormalY = hit[4];
            surface.ringNormalZ = hit[5];
            surface.groundY = hit[1];
        } else {
            surface.ringX = px + nx * 0.04;
            surface.ringY = py + ny * 0.04;
            surface.ringZ = pz + nz * 0.04;
            surface.ringNormalX = nx;
            surface.ringNormalY = ny;
            surface.ringNormalZ = nz;
            surface.groundY = Double.NaN;
        }
    }

    /**
     * Where a ray from a point, by a delta, first enters the box through a face it is moving into; null when it
     * starts inside or misses.
     */
    static double[] clip(HitEvent box, double x, double y, double z, double dx, double dy, double dz) {
        double best = 1;
        double[] point = null;
        double[] faces = {dx > 1e-7 ? box.minX : box.maxX, dy > 1e-7 ? box.minY : box.maxY,
                dz > 1e-7 ? box.minZ : box.maxZ};
        double[] origin = {x, y, z};
        double[] delta = {dx, dy, dz};
        double[] min = {box.minX, box.minY, box.minZ};
        double[] max = {box.maxX, box.maxY, box.maxZ};
        for (int axis = 0; axis < 3; axis++) {
            if (Math.abs(delta[axis]) <= 1e-7) {
                continue;
            }
            double t = (faces[axis] - origin[axis]) / delta[axis];
            if (!(0 < t && t < best)) {
                continue;
            }
            int a = (axis + 1) % 3;
            int b = (axis + 2) % 3;
            double pa = origin[a] + t * delta[a];
            double pb = origin[b] + t * delta[b];
            if (min[a] - 1e-7 < pa && pa < max[a] + 1e-7 && min[b] - 1e-7 < pb && pb < max[b] + 1e-7) {
                best = t;
                point = new double[] {x + t * dx, y + t * dy, z + t * dz};
            }
        }
        return point;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private int primary() {
        return themeColors.isOn() ? Colors.THEME_PRIMARY : color.argb();
    }

    private int secondary() {
        return themeColors.isOn() ? Colors.THEME_SECONDARY : gradient.argb();
    }

    /** A burst at a target standing at (x, y, z), its box this wide and tall; {@link #surface} says where it hit. */
    private void spawnBurst(double x, double y, double z, double width, double height) {
        double amountScale = amount.get() / 18;
        double sizeScale = size.get() / 0.08;
        double lifeScale = lifetime.get() / 0.8;
        boolean heavy = preset.is("Heavy");
        boolean petal = preset.is("Petal");
        boolean energy = preset.is("Energy");
        boolean spark = preset.is("Spark");
        HitParticles.Burst b = burst;
        b.maximum = maximum.intValue();
        b.viewDistance = distance.get();
        b.spreadX = b.spreadZ = Math.max(0.08, width * 0.45);
        b.spreadY = Math.min(0.4, height * 0.22);
        b.floorY = surface.groundY;
        b.normalX = surface.ringNormalX;
        b.normalY = surface.ringNormalY;
        b.normalZ = surface.ringNormalZ;
        b.simple = false;
        b.rainbow = false;
        b.fadePower = 1;
        b.minSpin = Double.NaN;
        b.sheet = energy ? HitParticles.Sheet.ENERGY : HitParticles.Sheet.EFFECTS;
        if (particles.isOn() && preset.is("Bloom")) {
            b.sheet = HitParticles.Sheet.BLOOM;
            b.shape = HitParticles.Shape.POINT;
            b.style = HitParticles.Style.GLOW;
            b.bounces = false;
            b.count = bloomCount.intValue();
            b.minSize = b.maxSize = bloomSize.get() * 0.5;
            b.minLife = b.maxLife = bloomLifetime.get();
            b.color = b.endColor = primary();
            b.glow = bloom.isOn();
            b.additive = true;
            b.speed = bloomSpread.get() * 20;
            b.horizontal = 1;
            b.biasX = b.biasY = b.biasZ = 0;
            b.delay = 0;
            // Per-tick settings in blocks per tick: the field wants seconds.
            b.gravity = bloomGravity.get() * 400;
            b.dampingRate = -Math.log(0.98) * 20;
            b.wobble = 0;
            b.simple = true;
            b.rainbow = !themeColors.isOn() && bloomColorAnimation.isOn();
            b.fade = AlphaCurve.LINEAR;
            b.fadePower = bloomFadeSpeed.get();
            b.sizeCurve = SizeCurve.CONSTANT;
            b.minSpin = Math.toRadians(20);
            b.maxSpin = Math.toRadians(80);
            field.spawn(x, y + height * 0.5 + 0.1, z, b);
        } else if (particles.isOn() && preset.is("Cash")) {
            layer(HitParticles.Style.BILL, 18 * amountScale, 0.17 * sizeScale, 0.25 * sizeScale,
                    0.9 * lifeScale, 1.5 * lifeScale, 1.25, 1.15, 0.22, false);
        } else if (particles.isOn()) {
            layer(HitParticles.Style.GLOW, (energy ? 10 : !spark && !petal ? 6 : 4) * amountScale,
                    0.065 * sizeScale, 0.13 * sizeScale, 0.3 * lifeScale, 0.6 * lifeScale, 0.35, 0.05, 0.35, true);
            layer(HitParticles.Style.SPARK, (petal ? 6 : spark ? 36 : heavy ? 18 : energy ? 12 : 8) * amountScale,
                    0.018 * sizeScale, 0.04 * sizeScale, 0.28 * lifeScale, 0.55 * lifeScale,
                    heavy ? 4.2 : 3.2, 0.8, 0.08, true);
            HitParticles.Style accent = petal ? HitParticles.Style.PETAL : heavy ? HitParticles.Style.CRYSTAL
                    : energy ? HitParticles.Style.TRIANGLE : spark ? HitParticles.Style.STREAK : chosenAccent();
            layer(accent, (petal ? 52 : heavy ? 38 : energy ? 34 : spark ? 14 : 36) * amountScale,
                    (spark ? 0.025 : heavy ? 0.07 : 0.045) * sizeScale, (spark ? 0.065 : heavy ? 0.14 : 0.09) * sizeScale,
                    (spark ? 0.35 : 0.65) * lifeScale, (spark ? 0.7 : 1.2) * lifeScale,
                    petal ? 0.65 : heavy ? 1.8 : 1.1, petal ? 0.15 : heavy ? 1.5 : 0.45, petal ? 0.35 : energy ? 0.4 : 0.1,
                    false);
        }
        if (particles.isOn() && hitTrails.isOn() && !preset.is("Bloom")) {
            layer(HitParticles.Style.STREAK, 6 * amountScale, 0.025 * sizeScale, 0.055 * sizeScale,
                    0.25 * lifeScale, 0.5 * lifeScale, 3.0, 0.1, 0, true);
        }
        if (hitRings.isOn()) {
            b.sheet = energy ? HitParticles.Sheet.ENERGY : HitParticles.Sheet.EFFECTS;
            b.simple = false;
            b.rainbow = false;
            b.fadePower = 1;
            b.bounces = false;
            b.delay = 0;
            b.color = primary();
            b.endColor = secondary();
            b.glow = bloom.isOn();
            b.shape = HitParticles.Shape.POINT;
            b.style = HitParticles.Style.RING;
            b.count = 1;
            b.minLife = b.maxLife = ringFade.get();
            b.ringRadius = ringSize.get() * ringSpeed.get();
            b.ringWidth = ringThickness.get();
            b.additive = true;
            b.fade = AlphaCurve.QUICK_FADE;
            field.spawn(surface.ringX, surface.ringY, surface.ringZ, b);
            if (heavy || energy) {
                b.delay = 0.075;
                b.ringRadius *= 1.25;
                field.spawn(surface.ringX + surface.ringNormalX * 0.005, surface.ringY + surface.ringNormalY * 0.005,
                        surface.ringZ + surface.ringNormalZ * 0.005, b);
            }
        }
        if (screenImpact.isOn()) {
            impactTick = ticks;
            impactColor = primary();
        }
    }

    private HitParticles.Style chosenAccent() {
        return HitParticles.Style.valueOf(particleType.get().toUpperCase(Locale.ROOT));
    }

    /**
     * One layer of a burst at the hit point: glows start anywhere in the target's box, everything else in a ball
     * and a moment later; sparks and streaks shoot out along the hit's direction.
     */
    private void layer(HitParticles.Style style, double count, double minSize, double maxSize, double minLife,
                       double maxLife, double speed, double gravity, double wobble, boolean additive) {
        boolean streaky = style == HitParticles.Style.SPARK || style == HitParticles.Style.STREAK;
        boolean glowy = style == HitParticles.Style.GLOW;
        HitParticles.Burst b = burst;
        b.style = style;
        b.bounces = style == HitParticles.Style.CRYSTAL;
        b.delay = !glowy && !streaky ? 0.025 : 0;
        b.shape = glowy ? HitParticles.Shape.BOX : HitParticles.Shape.BALL;
        b.biasY = style == HitParticles.Style.BILL ? 0.65 : style == HitParticles.Style.PETAL ? 0.35 : 0.15;
        b.color = streaky ? Colors.lerp(primary(), Colors.WHITE, 0.65f)
                : Colors.withAlpha(primary(), glowy ? 0.52f : 0.92f);
        b.endColor = Colors.withAlpha(secondary(), glowy ? 0.16f : 0.65f);
        if (style == HitParticles.Style.BILL) {
            b.color = b.endColor = Colors.WHITE;
        }
        b.glow = bloom.isOn() && additive;
        b.horizontal = streaky ? 0.65 : 1;
        double outward = streaky ? speed * 0.95 : 0;
        b.biasX = surface.normalX * outward;
        b.biasY += surface.normalY * outward;
        b.biasZ = surface.normalZ * outward;
        b.count = (int) Math.round(count);
        b.minSize = minSize;
        b.maxSize = maxSize;
        b.minLife = minLife;
        b.maxLife = maxLife;
        b.speed = streaky ? speed * 0.3 : speed;
        b.gravity = gravity;
        b.wobble = wobble;
        b.additive = additive;
        b.dampingRate = streaky ? 2.4 : style == HitParticles.Style.PETAL ? 0.8 : 1.4;
        b.maxSpin = style == HitParticles.Style.BILL ? 3.2 : style == HitParticles.Style.PETAL ? 2.1
                : style == HitParticles.Style.CRYSTAL ? 5.0 : 3.0;
        b.fade = glowy ? AlphaCurve.QUICK_FADE : AlphaCurve.HOLD_FADE;
        b.sizeCurve = glowy ? SizeCurve.POP : streaky ? SizeCurve.SHRINK : SizeCurve.CONSTANT;
        field.spawn(surface.x, surface.y, surface.z, b);
    }

    @Override
    public void render(EffectFrame frame, Mesh mesh) {
        field.render(frame, mesh);
        double elapsed = (ticks - impactTick + frame.partialTicks) * 0.05;
        if (elapsed >= 0 && elapsed < IMPACT_SECONDS) {
            double strength = 1 - elapsed / IMPACT_SECONDS;
            screenImpact(frame, mesh, (float) (strength * strength));
        }
    }

    /**
     * The reference grades the frame for a moment: a little brighter, its edges and center washed with the hit
     * color. Drawn here as additive light on a grid across the view, just in front of the eye.
     */
    private void screenImpact(EffectFrame frame, Mesh mesh, float strength) {
        float fx = frame.upY * frame.rightZ - frame.upZ * frame.rightY;
        float fy = frame.upZ * frame.rightX - frame.upX * frame.rightZ;
        float fz = frame.upX * frame.rightY - frame.upY * frame.rightX;
        double depth = 0.25;
        double halfHeight = depth * frame.tanHalfFov;
        double halfWidth = halfHeight * frame.aspect;
        double cx = frame.cameraX + fx * depth;
        double cy = frame.cameraY + fy * depth;
        double cz = frame.cameraZ + fz * depth;
        int columns = 16;
        int rows = 9;
        for (int i = 0; i < columns; i++) {
            for (int j = 0; j < rows; j++) {
                double u0 = -1 + 2.0 * i / columns;
                double u1 = -1 + 2.0 * (i + 1) / columns;
                double v0 = -1 + 2.0 * j / rows;
                double v1 = -1 + 2.0 * (j + 1) / rows;
                mesh.quad(Mesh.Layer.ADDITIVE_THROUGH_WALLS,
                        cornerX(frame, cx, u0, v0, halfWidth, halfHeight),
                        cornerY(frame, cy, u0, v0, halfWidth, halfHeight),
                        cornerZ(frame, cz, u0, v0, halfWidth, halfHeight), impactLight(u0, v0, strength),
                        cornerX(frame, cx, u1, v0, halfWidth, halfHeight),
                        cornerY(frame, cy, u1, v0, halfWidth, halfHeight),
                        cornerZ(frame, cz, u1, v0, halfWidth, halfHeight), impactLight(u1, v0, strength),
                        cornerX(frame, cx, u1, v1, halfWidth, halfHeight),
                        cornerY(frame, cy, u1, v1, halfWidth, halfHeight),
                        cornerZ(frame, cz, u1, v1, halfWidth, halfHeight), impactLight(u1, v1, strength),
                        cornerX(frame, cx, u0, v1, halfWidth, halfHeight),
                        cornerY(frame, cy, u0, v1, halfWidth, halfHeight),
                        cornerZ(frame, cz, u0, v1, halfWidth, halfHeight), impactLight(u0, v1, strength));
            }
        }
    }

    private static double cornerX(EffectFrame f, double center, double u, double v, double halfWidth, double halfHeight) {
        return center + f.rightX * u * halfWidth + f.upX * v * halfHeight;
    }

    private static double cornerY(EffectFrame f, double center, double u, double v, double halfWidth, double halfHeight) {
        return center + f.rightY * u * halfWidth + f.upY * v * halfHeight;
    }

    private static double cornerZ(EffectFrame f, double center, double u, double v, double halfWidth, double halfHeight) {
        return center + f.rightZ * u * halfWidth + f.upZ * v * halfHeight;
    }

    /**
     * Light added at a point of the view (-1 to 1 across and up): the hit color at up to 2.6% toward the edges and
     * 1.2% at the center, and an even 2.3% standing in for the reference's 4.6% exposure lift.
     */
    private int impactLight(double u, double v, float strength) {
        double r2 = u * u + v * v;
        double edge = smoothstep(0.25, 1.6, r2);
        double tint = edge * 0.026 + Math.exp(-r2 * 5) * 0.012;
        double lift = 0.023;
        int argb = impactColor;
        int r = channel(((argb >> 16) & 0xFF) / 255.0 * tint + lift, strength);
        int g = channel(((argb >> 8) & 0xFF) / 255.0 * tint + lift, strength);
        int b = channel((argb & 0xFF) / 255.0 * tint + lift, strength);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static int channel(double light, float strength) {
        return (int) Math.round(Math.min(1, light * strength) * 255);
    }

    private static double smoothstep(double edge0, double edge1, double x) {
        double t = clamp((x - edge0) / (edge1 - edge0), 0, 1);
        return t * t * (3 - 2 * t);
    }

    /** Where a hit lands; see {@link #sample}. */
    private static final class Surface {
        double x, y, z;
        double normalX, normalY, normalZ;
        double ringX, ringY, ringZ;
        double ringNormalX, ringNormalY, ringNormalZ;
        double groundY;
    }
}
