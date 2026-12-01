package cc.recte.module.impl;

import cc.recte.module.impl.effect.Colors;
import cc.recte.module.impl.effect.EffectFrame;
import cc.recte.module.impl.effect.EffectModule;
import cc.recte.module.impl.effect.EffectWorld;
import cc.recte.module.impl.effect.Easing;
import cc.recte.module.impl.effect.Mesh;
import cc.recte.module.impl.effect.PlayerState;
import cc.recte.module.impl.effect.Sprite;
import cc.recte.module.impl.world2.EnderPearls;
import cc.recte.platform.Services;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ColorSetting;
import cc.recte.setting.NumberSetting;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Glowing trails behind every thrown ender pearl within 128 blocks, yours or not. From its second tick in view, a
 * pearl sheds a burst of soft sprites each tick that drift apart, sink and fade.
 */
public final class PearlParticles extends EffectModule {
    private static final int MAX_PEARLS = 32;
    private static final int MAX_PARTICLES = 4096;
    private static final double RANGE_SQ = 128 * 128;
    /** Moving further in one tick is a teleport, after which the trails start over. */
    private static final double TELEPORT_SQ = 16 * 16;
    private static final double TICK_SECONDS = 0.05;
    /** The share of its velocity a particle keeps each tick. */
    private static final double DRAG = 0.96;
    /** The bloom stand-in other effects use: a halo this many times the sprite's size, at this share of its alpha. */
    private static final float HALO_SIZE = 2.4f;
    private static final float HALO_ALPHA = 0.3f;

    // Ordered as the reference's inspector groups them: the trail, its colors, then drift and fade.
    private final NumberSetting spawnRate = add(new NumberSetting("Spawn Rate", "Particles per pearl each tick",
            10, 1, 10, 1));
    private final NumberSetting size = add(new NumberSetting("Size", "Billboard width in blocks", 0.3, 0.05, 0.5, 0.01));
    private final NumberSetting lifetime = add(new NumberSetting("Lifetime", "Seconds", 0.5, 0.5, 3, 0.1));
    private final BooleanSetting colorAnimation = add(new BooleanSetting("Color Animation",
            "Animate the theme gradient", false));
    private final ColorSetting color = add(new ColorSetting("Color", "Particle tint", 0xFF78B3FF));
    private final NumberSetting spread = add(new NumberSetting("Spread", "Initial velocity spread", 0.2, 0.01, 0.2, 0.01));
    private final NumberSetting gravity = add(new NumberSetting("Gravity", "Downward acceleration per tick",
            0.008, 0, 0.03, 0.001));
    private final NumberSetting fadeSpeed = add(new NumberSetting("Fade Speed", "Opacity fade exponent", 2, 0.3, 2, 0.1));

    /** Pearl entities by id, at most {@link #MAX_PEARLS}; only a pearl seen on an earlier tick sheds particles. */
    private final Map<Integer, Object> tracked = new HashMap<Integer, Object>();
    private final Map<Integer, Object> present = new HashMap<Integer, Object>();
    private final Set<Integer> seen = new HashSet<Integer>();
    private final List<EnderPearls.Pearl> scanned = new ArrayList<EnderPearls.Pearl>();
    private final List<Mote> motes = new ArrayList<Mote>();
    private final Random random = new Random();
    private EnderPearls pearls;
    private boolean placed;
    private double lastX, lastY, lastZ;
    private int ticks;
    private int spawned;

    public PearlParticles() {
        this(null);
    }

    /** Takes pearls from {@code pearls}, or from the version's {@link EnderPearls} when it is null. */
    PearlParticles(EnderPearls pearls) {
        super("Pearl Particles", "Gives ender pearls a glowing trail");
        this.pearls = pearls;
        color.visibleWhen(() -> !colorAnimation.isOn());
    }

    @Override
    public void clear() {
        tracked.clear();
        motes.clear();
        placed = false;
        spawned = 0;
    }

    @Override
    public void tick(EffectWorld world) {
        PlayerState player = world.player();
        if (placed && distanceSq(player.x - lastX, player.y - lastY, player.z - lastZ) > TELEPORT_SQ) {
            clear();
        }
        placed = true;
        lastX = player.x;
        lastY = player.y;
        lastZ = player.z;
        ticks++;
        double now = ticks * TICK_SECONDS;

        if (pearls == null) {
            pearls = Services.get(EnderPearls.class);
        }
        scanned.clear();
        pearls.collect(scanned);
        present.clear();
        for (EnderPearls.Pearl pearl : scanned) {
            present.put(pearl.id, pearl.entity);
        }
        // A pearl that left the world, or came back into view as a new entity, frees its place.
        for (Iterator<Map.Entry<Integer, Object>> it = tracked.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, Object> entry = it.next();
            if (present.get(entry.getKey()) != entry.getValue()) {
                it.remove();
            }
        }
        seen.clear();
        int inRange = 0;
        for (EnderPearls.Pearl pearl : scanned) {
            if (distanceSq(pearl.x - player.x, pearl.y - player.y, pearl.z - player.z) > RANGE_SQ) {
                continue;
            }
            if (++inRange > MAX_PEARLS) {
                break;
            }
            seen.add(pearl.id);
            if (tracked.get(pearl.id) == pearl.entity) {
                shed(pearl, now);
            }
            if (tracked.size() < MAX_PEARLS || tracked.containsKey(pearl.id)) {
                tracked.put(pearl.id, pearl.entity);
            }
        }
        tracked.keySet().retainAll(seen);
        // Holds no entity past the tick, so a world that closes can be collected.
        scanned.clear();
        present.clear();
        double life = lifetime.get();
        motes.removeIf(mote -> mote.step(now, life));
    }

    private void shed(EnderPearls.Pearl pearl, double now) {
        double reach = spread.get();
        int count = spawnRate.intValue();
        for (int i = 0; i < count && motes.size() < MAX_PARTICLES; i++) {
            motes.add(new Mote(pearl.x, pearl.y, pearl.z,
                    (random.nextDouble() * 2 - 1) * reach,
                    (random.nextDouble() * 2 - 1) * reach * 0.25,
                    (random.nextDouble() * 2 - 1) * reach,
                    gravity.get(), now, spawned++));
        }
    }

    @Override
    public void render(EffectFrame frame, Mesh mesh) {
        float partial = frame.partialTicks;
        double now = (ticks + partial) * TICK_SECONDS;
        double life = lifetime.get();
        double fadeExponent = fadeSpeed.get();
        for (Mote mote : motes) {
            float age = Easing.clamp01((float) ((now - mote.born) / life));
            float alpha = (float) Math.pow(1 - age, fadeExponent);
            if (alpha < 0.001f) {
                continue;
            }
            // Each particle is born nearly white-hot and settles into its color.
            int argb = Colors.whiten(baseColor(mote, now), 0.22f * (float) Math.pow(1 - age, 4));
            argb = Colors.scaleAlpha(argb, alpha);
            float halfSize = width(size.floatValue(), age, mote.seed) / 2;
            double x = mote.prevX + (mote.x - mote.prevX) * partial;
            double y = mote.prevY + (mote.y - mote.prevY) * partial;
            double z = mote.prevZ + (mote.z - mote.prevZ) * partial;
            mesh.sprite(Mesh.Layer.ADDITIVE, Sprite.BLOOM, x, y, z, halfSize, 0f, argb);
            mesh.sprite(Mesh.Layer.ADDITIVE, Sprite.BLOOM, x, y, z, halfSize * HALO_SIZE, 0f,
                    Colors.scaleAlpha(argb, HALO_ALPHA));
        }
    }

    private int baseColor(Mote mote, double now) {
        if (!colorAnimation.isOn()) {
            return color.argb();
        }
        float wave = (float) (0.5 + 0.5 * Math.sin(now * 2 + mote.seed * 0.04));
        return Colors.lerp(Colors.THEME_PRIMARY, Colors.THEME_SECONDARY, wave);
    }

    /**
     * A particle's width in blocks at {@code age} (0..1 of its life): Size, scaled by 0.74 to 1 from a hash of its
     * seed so the trail is uneven, shrinking smoothly by up to 55% as it ages.
     */
    static float width(float size, float age, int seed) {
        int hash = seed * 0x9E3779B9;
        hash ^= hash >>> 16;
        float jitter = 0.74f + 0.26f * ((hash >>> 8) & 0xFFFF) / 65535f;
        return size * jitter * (1 - 0.55f * Easing.smooth(age));
    }

    private static double distanceSq(double dx, double dy, double dz) {
        return dx * dx + dy * dy + dz * dz;
    }

    /** One trail particle, moved at 20 Hz and drawn interpolated between ticks. */
    private static final class Mote {
        double x, y, z;
        double prevX, prevY, prevZ;
        double vx, vy, vz;
        final double gravity;
        /** Effect-tick seconds at its birth. */
        final double born;
        final int seed;

        Mote(double x, double y, double z, double vx, double vy, double vz, double gravity, double born, int seed) {
            this.x = prevX = x;
            this.y = prevY = y;
            this.z = prevZ = z;
            this.vx = vx;
            this.vy = vy;
            this.vz = vz;
            this.gravity = gravity;
            this.born = born;
            this.seed = seed;
        }

        /** Moves one tick and returns whether its life is over by {@code now}. */
        boolean step(double now, double life) {
            prevX = x;
            prevY = y;
            prevZ = z;
            x += vx;
            y += vy;
            z += vz;
            vx *= DRAG;
            vy = (vy - gravity) * DRAG;
            vz *= DRAG;
            return now - born >= life;
        }
    }
}
