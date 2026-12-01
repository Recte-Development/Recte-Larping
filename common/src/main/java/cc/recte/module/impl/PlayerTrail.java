package cc.recte.module.impl;

import cc.recte.module.impl.effect.AlphaCurve;
import cc.recte.module.impl.effect.Avatar;
import cc.recte.module.impl.effect.BodyPart;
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
import cc.recte.module.impl.effect.TrackedEntity;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ColorSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;
import cc.recte.setting.Setting;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Random;

/**
 * Ribbons that trail behind your own player, or fading copies of your pose ("Ghost Echo"), with particles shed
 * as you move.
 */
public final class PlayerTrail extends EffectModule {
    private static final int CAPACITY = 128;
    private static final int SUBDIVISIONS = 3;
    private static final int BUILT = (CAPACITY - 1) * SUBDIVISIONS + 1;
    private static final float TAPER = 0.18f;
    private static final float GHOST_RANGE = 48f;

    private final ModeSetting style = add(new ModeSetting("Style", "Movement effect", "Ribbon",
            "Ribbon", "Glow", "Comet", "Ghost Echo", "Helix", "Stardust"));
    private final BooleanSetting player = add(new BooleanSetting("Player", "Trail behind yourself", true));
    private final BooleanSetting entities = add(new BooleanSetting("Entities", "Nearby living entities", false));
    private final BooleanSetting projectiles = add(new BooleanSetting("Projectiles", "Arrows and projectiles", true));
    private final BooleanSetting fullBody = add(new BooleanSetting("Full Body",
            "Span the whole body instead of a low band at the feet", true));
    private final ModeSetting ghostStyle = add(new ModeSetting("Ghost Style", "Snapshot material", "Original",
            "Original", "Theme Tint", "Custom Tint", "Hologram", "Silhouette"));
    private final NumberSetting width = add(new NumberSetting("Width", "Strand thickness", 0.12, 0.02, 0.6, 0.01));
    private final ColorSetting color = add(new ColorSetting("Color", "Head color", Colors.THEME_PRIMARY));
    private final ColorSetting gradient = add(new ColorSetting("Gradient", "Tail color", Colors.THEME_SECONDARY));
    private final BooleanSetting bloom = add(new BooleanSetting("Bloom", "Soft glow around particles and heads", true));
    private final NumberSetting ghostOpacity = add(new NumberSetting("Ghost Opacity", "Starting opacity",
            0.45, 0.05, 0.9, 0.05));
    private final NumberSetting lifetime = add(new NumberSetting("Lifetime", "Seconds", 1.2, 0.2, 5, 0.1));
    private final ModeSetting alphaCurve = add(new ModeSetting("Alpha Curve", "Trail lifetime fade", "LINEAR",
            "LINEAR", "SMOOTH", "FADE_IN_OUT", "HOLD_FADE", "QUICK_FADE"));
    private final ModeSetting widthCurve = add(new ModeSetting("Width Curve", "Strand taper", "TAPER_TAIL",
            "CONSTANT", "TAPER_TAIL", "TAPER_BOTH", "HEAD_HEAVY"));
    private final BooleanSetting smoothing = add(new BooleanSetting("Smoothing", "Smooth trail curves", true));
    private final BooleanSetting trailParticles = add(new BooleanSetting("Trail Particles",
            "Style particles shed from the whole body while moving", true));
    private final NumberSetting particleDensity = add(new NumberSetting("Particle Density",
            "Particles per block travelled", 1, 0.25, 3, 0.05));
    private final NumberSetting snapshotInterval = add(new NumberSetting("Snapshot Interval",
            "Seconds between frozen poses", 1.2, 0.1, 4, 0.1));
    private final NumberSetting ghostLifetime = add(new NumberSetting("Ghost Lifetime", "Seconds until fully faded",
            2.4, 0.3, 8, 0.1));
    private final ModeSetting ghostFade = add(new ModeSetting("Ghost Fade", "Lifetime opacity", "Smooth",
            "Smooth", "Linear"));
    private final NumberSetting maximumGhosts = add(new NumberSetting("Maximum Ghosts", "Hard snapshot limit",
            6, 1, 12, 1));

    private final Random random = new Random();
    private final ParticlePool particles = new ParticlePool(2048);
    private final ArrayDeque<Ghost> ghosts = new ArrayDeque<Ghost>();
    private int ticks;

    /** Your own trail, nearby living entities' trails and projectile trails, by entity id. */
    private final History self = new History();
    private final Map<Integer, History> bodies = new HashMap<Integer, History>();
    private final Map<Integer, History> shots = new HashMap<Integer, History>();

    // The trail as drawn this frame: points along the spline, tail first.
    private final double[] keyX = new double[CAPACITY];
    private final double[] keyY = new double[CAPACITY];
    private final double[] keyZ = new double[CAPACITY];
    private final float[] keyHeight = new float[CAPACITY];
    private final float[] keyLife = new float[CAPACITY];
    private final double[] keyPath = new double[CAPACITY];
    private final double[] builtX = new double[BUILT];
    private final double[] builtY = new double[BUILT];
    private final double[] builtZ = new double[BUILT];
    private final float[] builtHeight = new float[BUILT];
    private final float[] builtLife = new float[BUILT];
    private final double[] builtPath = new double[BUILT];
    private final float[] sideX = new float[BUILT];
    private final float[] sideZ = new float[BUILT];
    private int built;
    private final double[] splinePoint = new double[3];

    // One strand of the current frame, before it goes to the mesh.
    private final double[] strandX = new double[BUILT];
    private final double[] strandY = new double[BUILT];
    private final double[] strandZ = new double[BUILT];
    private final float[] strandWidth = new float[BUILT];
    private final int[] strandColor = new int[BUILT];

    // Ghost Echo capture.
    private boolean ghostAnchored;
    private float lastSnapshot;
    private double snapshotX, snapshotY, snapshotZ;

    public PlayerTrail() {
        super("Player Trail", "Leaves a fading trail and copies of your player behind you");
        Setting.Condition ghost = () -> style.is("Ghost Echo");
        Setting.Condition ribbons = () -> !style.is("Ghost Echo");
        ghostStyle.visibleWhen(ghost);
        ghostOpacity.visibleWhen(ghost);
        snapshotInterval.visibleWhen(ghost);
        ghostLifetime.visibleWhen(ghost);
        ghostFade.visibleWhen(ghost);
        maximumGhosts.visibleWhen(ghost);
        player.visibleWhen(ribbons);
        entities.visibleWhen(ribbons);
        projectiles.visibleWhen(ribbons);
        fullBody.visibleWhen(ribbons);
        width.visibleWhen(ribbons);
        gradient.visibleWhen(ribbons);
        lifetime.visibleWhen(ribbons);
        alphaCurve.visibleWhen(ribbons);
        smoothing.visibleWhen(ribbons);
        widthCurve.visibleWhen(() -> !style.is("Ghost Echo") && !style.is("Comet") && !style.is("Stardust"));
        color.visibleWhen(() -> !style.is("Ghost Echo") || ghostStyle.is("Custom Tint") || ghostStyle.is("Hologram")
                || ghostStyle.is("Silhouette"));
        particleDensity.visibleWhen(trailParticles::isOn);
        style.onChange(this::clear);
    }

    @Override
    public void clear() {
        particles.clear();
        ghosts.clear();
        self.clear();
        bodies.clear();
        shots.clear();
        ghostAnchored = false;
    }

    @Override
    public void tick(EffectWorld world) {
        ticks++;
        PlayerState p = world.player();
        int maxAge = Math.round(lifetime.floatValue() * 20f);
        self.prune(ticks, maxAge);
        prune(bodies, maxAge);
        prune(shots, maxAge);
        boolean ghostEcho = style.is("Ghost Echo");
        if (!ghostEcho && player.isOn() && p.alive) {
            sample(self, p.x, p.y, p.z, fullBody.isOn() ? p.height : 0.3f, p.width);
        }
        particles.tick(1f);
        if (trailParticles.isOn() && (ghostEcho || player.isOn())) {
            shed(p.x, p.y, p.z, p.prevX, p.prevY, p.prevZ, p.width, ghostEcho || fullBody.isOn() ? p.height : 0.3f, 1f);
        }
        if (!ghostEcho && (entities.isOn() || projectiles.isOn())) {
            trailOthers(world);
        }
        if (ghostEcho) {
            captureGhost(world, p);
        }
        float now = ticks * 0.05f;
        for (Iterator<Ghost> it = ghosts.iterator(); it.hasNext(); ) {
            if (now - it.next().born >= ghostLifetime.floatValue()) {
                it.remove();
            }
        }
        while (ghosts.size() > maximumGhosts.intValue()) {
            ghosts.removeFirst();
        }
    }

    /**
     * Up to 15 living entities trail like you, shedding a third as many particles, and up to 31 projectiles leave a
     * thin ribbon, as the reference limits them; at most 32 projectile trails are kept.
     */
    private void trailOthers(EffectWorld world) {
        int living = 0;
        int flying = 0;
        for (TrackedEntity entity : world.nearby()) {
            if (entities.isOn() && entity.living && living < 15) {
                History history = bodies.get(entity.entityId);
                if (history == null) {
                    history = new History();
                    bodies.put(entity.entityId, history);
                }
                float height = fullBody.isOn() ? entity.height : 0.3f;
                sample(history, entity.x, entity.y, entity.z, height, entity.width);
                if (trailParticles.isOn()) {
                    shed(entity.x, entity.y, entity.z, entity.prevX, entity.prevY, entity.prevZ, entity.width, height,
                            0.35f);
                }
                living++;
            } else if (projectiles.isOn() && entity.projectile) {
                History history = shots.get(entity.entityId);
                if (history == null) {
                    if (shots.size() >= 32) {
                        continue;
                    }
                    history = new History();
                    shots.put(entity.entityId, history);
                }
                sample(history, entity.x, entity.y + 0.15, entity.z, 0f, 0f);
                if (++flying >= 31) {
                    break;
                }
            }
        }
    }

    private void prune(Map<Integer, History> histories, int maxAge) {
        for (Iterator<History> it = histories.values().iterator(); it.hasNext(); ) {
            History history = it.next();
            history.prune(ticks, maxAge);
            if (history.length == 0) {
                it.remove();
            }
        }
    }

    /** Records where the feet are, skipping tiny moves and starting over after a teleport. */
    private void sample(History h, double x, double y, double z, float rawHeight, float rawSpan) {
        float height = Math.max(0.1f, Math.min(6f, rawHeight));
        float span = Math.max(0.1f, Math.min(4f, rawSpan));
        if (h.length > 0) {
            int last = (h.first + h.length - 1) % CAPACITY;
            double dx = x - h.x[last];
            double dy = y - h.y[last];
            double dz = z - h.z[last];
            double distanceSq = dx * dx + dy * dy + dz * dz;
            if (distanceSq > 64) {
                h.length = 0;
            } else if (distanceSq < 4e-4 && Math.abs(height - h.height[last]) < 0.02f) {
                return;
            } else {
                h.travelled += Math.sqrt(distanceSq);
            }
        }
        if (h.length == CAPACITY) {
            h.first = (h.first + 1) % CAPACITY;
            h.length--;
        }
        int slot = (h.first + h.length) % CAPACITY;
        h.x[slot] = x;
        h.y[slot] = y;
        h.z[slot] = z;
        h.height[slot] = height;
        h.width[slot] = span;
        h.tick[slot] = ticks;
        h.path[slot] = h.travelled;
        h.length++;
    }

    @Override
    public void render(EffectFrame frame, Mesh mesh) {
        particles.render(frame, mesh, 64f);
        if (style.is("Ghost Echo")) {
            drawGhosts(frame, mesh);
            return;
        }
        float time = (ticks + frame.partialTicks) * 0.05f;
        drawBody(frame, mesh, self, time);
        for (History body : bodies.values()) {
            drawBody(frame, mesh, body, time);
        }
        for (History shot : shots.values()) {
            if (shot.length >= 2 && buildTrail(frame, shot)) {
                projectileRibbon(mesh);
            }
        }
    }

    private void drawBody(EffectFrame frame, Mesh mesh, History history, float time) {
        if (history.length < 2 || !buildTrail(frame, history)) {
            return;
        }
        String name = style.get();
        if (name.equals("Ribbon")) {
            ribbon(frame, mesh, time);
        } else if (name.equals("Glow")) {
            glow(frame, mesh, time);
        } else if (name.equals("Comet")) {
            comet(frame, mesh, time);
        } else if (name.equals("Helix")) {
            helix(frame, mesh, time);
        } else {
            sheet(frame, mesh, 4, Sprite.BAND, Mesh.Layer.ADDITIVE, time, 0.07f, 7f, 3f, true);
        }
    }

    /**
     * Turns the trail points into the frame's curve, tail first, with the head eased toward this frame and a
     * horizontal side vector per point. False if nothing is left to draw.
     */
    private boolean buildTrail(EffectFrame frame, History h) {
        float partial = frame.partialTicks;
        float window = 20f * lifetime.floatValue();
        for (int i = 0; i < h.length; i++) {
            int slot = (h.first + i) % CAPACITY;
            keyX[i] = h.x[slot];
            keyY[i] = h.y[slot];
            keyZ[i] = h.z[slot];
            keyHeight[i] = h.height[slot];
            keyPath[i] = h.path[slot];
            keyLife[i] = Easing.clamp01(1f - (ticks + partial - h.tick[slot]) / window);
        }
        int newest = h.length - 1;
        if (h.tick[(h.first + newest) % CAPACITY] == ticks) {
            keyX[newest] = keyX[newest - 1] + (keyX[newest] - keyX[newest - 1]) * partial;
            keyY[newest] = keyY[newest - 1] + (keyY[newest] - keyY[newest - 1]) * partial;
            keyZ[newest] = keyZ[newest - 1] + (keyZ[newest] - keyZ[newest - 1]) * partial;
            keyHeight[newest] = keyHeight[newest - 1] + (keyHeight[newest] - keyHeight[newest - 1]) * partial;
            keyPath[newest] = keyPath[newest - 1] + (keyPath[newest] - keyPath[newest - 1]) * partial;
        }
        int steps = smoothing.isOn() ? SUBDIVISIONS : 1;
        built = 0;
        for (int i = 0; i < newest; i++) {
            for (int step = i == 0 ? 0 : 1; step <= steps; step++) {
                double u = (double) step / steps;
                if (steps > 1) {
                    int a = Math.max(0, i - 1);
                    int d = Math.min(newest, i + 2);
                    double x0 = i == 0 ? 2 * keyX[0] - keyX[1] : keyX[a];
                    double y0 = i == 0 ? 2 * keyY[0] - keyY[1] : keyY[a];
                    double z0 = i == 0 ? 2 * keyZ[0] - keyZ[1] : keyZ[a];
                    double x3 = i + 2 > newest ? 2 * keyX[newest] - keyX[newest - 1] : keyX[d];
                    double y3 = i + 2 > newest ? 2 * keyY[newest] - keyY[newest - 1] : keyY[d];
                    double z3 = i + 2 > newest ? 2 * keyZ[newest] - keyZ[newest - 1] : keyZ[d];
                    Splines.centripetal(x0, y0, z0, keyX[i], keyY[i], keyZ[i], keyX[i + 1], keyY[i + 1], keyZ[i + 1],
                            x3, y3, z3, u, splinePoint);
                    builtX[built] = splinePoint[0];
                    builtY[built] = splinePoint[1];
                    builtZ[built] = splinePoint[2];
                } else {
                    builtX[built] = keyX[i] + (keyX[i + 1] - keyX[i]) * u;
                    builtY[built] = keyY[i] + (keyY[i + 1] - keyY[i]) * u;
                    builtZ[built] = keyZ[i] + (keyZ[i + 1] - keyZ[i]) * u;
                }
                float k = (float) u;
                builtHeight[built] = keyHeight[i] + (keyHeight[i + 1] - keyHeight[i]) * k;
                builtLife[built] = keyLife[i] + (keyLife[i + 1] - keyLife[i]) * k;
                builtPath[built] = keyPath[i] + (keyPath[i + 1] - keyPath[i]) * u;
                built++;
            }
        }
        float lastSideX = 1f;
        float lastSideZ = 0f;
        for (int i = 0; i < built; i++) {
            int before = Math.max(0, i - 1);
            int after = Math.min(built - 1, i + 1);
            double dx = builtX[after] - builtX[before];
            double dz = builtZ[after] - builtZ[before];
            double horizontal = Math.sqrt(dx * dx + dz * dz);
            float sx = lastSideX;
            float sz = lastSideZ;
            if (horizontal > 1e-6) {
                sx = (float) (-dz / horizontal);
                sz = (float) (dx / horizontal);
                if (i > 0 && sx * lastSideX + sz * lastSideZ < 0f) {
                    sx = -sx;
                    sz = -sz;
                }
            }
            sideX[i] = sx;
            sideZ[i] = sz;
            lastSideX = sx;
            lastSideZ = sz;
        }
        return built >= 2;
    }

    private float widthCurve(float life) {
        String curve = style.is("Comet") ? "HEAD_HEAVY" : style.is("Stardust") ? "TAPER_TAIL" : widthCurve.get();
        if (curve.equals("CONSTANT")) {
            return 1f;
        }
        if (curve.equals("TAPER_TAIL")) {
            return life * life;
        }
        if (curve.equals("TAPER_BOTH")) {
            return (float) Math.sin(Math.PI * life);
        }
        return 1.4f * life * life * life;
    }

    private boolean tapered() {
        return style.is("Comet") || style.is("Stardust") || !widthCurve.is("CONSTANT");
    }

    private float alpha(float life) {
        return AlphaCurve.valueOf(alphaCurve.get()).at(1f - life);
    }

    /** Color along the trail: the head color at the newest end, the tail color at the oldest. */
    private int trailColor(float life) {
        return Colors.lerp(gradient.argb(), color.argb(), life);
    }

    /** Silk: a faint sheet with three waving strands over it, blended rather than added. */
    private void ribbon(EffectFrame frame, Mesh mesh, float time) {
        sheet(frame, mesh, 4, Sprite.BAND, Mesh.Layer.ALPHA, time, 0.10f, 0f, 0f, false);
        float[] fractions = {0.16f, 0.52f, 0.88f};
        int mid = Colors.lerp(color.argb(), gradient.argb(), 0.5f);
        for (int k = 0; k < 3; k++) {
            for (int i = 0; i < built; i++) {
                float life = builtLife[i];
                float age = 1f - life;
                float h = builtHeight[i];
                double s = builtPath[i];
                float lift = fractions[k] * h + 0.09f * h * age * (float) Math.sin(2.4 * s + 2.1 * k - 1.6 * time);
                float side = 0.16f * age * (float) Math.cos(1.8 * s + 1.7 * k - 1.2 * time);
                int shade = Colors.lerp(trailColor(life), mid, 0.18f * k);
                vertex(i, lift, side, 1.15f * width.floatValue() * widthCurve(life), shade, 0.9f * alpha(life));
            }
            flush(frame, mesh, Mesh.Layer.ALPHA, Sprite.BAND_CORE, false);
        }
    }

    /** Aura: a glowing sheet brightest at its edges, with glowing lines along its top and bottom. */
    private void glow(EffectFrame frame, Mesh mesh, float time) {
        sheet(frame, mesh, 6, Sprite.BAND, Mesh.Layer.ADDITIVE, time, 0.24f, 3.2f, 5f, true);
        float[] fractions = {0.97f, 0.04f};
        for (float fraction : fractions) {
            for (int i = 0; i < built; i++) {
                float life = builtLife[i];
                float w = widthCurve(life);
                float lift = builtHeight[i] * (0.5f + (fraction - 0.5f) * (0.25f + 0.75f * Math.min(1f, w)));
                vertex(i, lift, 0f, 0.55f * width.floatValue() * w, trailColor(life), alpha(life));
            }
            flush(frame, mesh, Mesh.Layer.ADDITIVE, Sprite.WHITE, true);
        }
    }

    /** A cone of light narrowing to the tail, two spirals around it and a bright core with a glowing head. */
    private void comet(EffectFrame frame, Mesh mesh, float time) {
        for (int k = -1; k <= 1; k++) {
            for (int i = 0; i < built; i++) {
                float life = builtLife[i];
                float h = builtHeight[i];
                vertex(i, h * (0.55f + 0.32f * k * life * life), 0f, 0.42f * h * life * life, trailColor(life),
                        0.13f * alpha(life));
            }
            flush(frame, mesh, Mesh.Layer.ADDITIVE, Sprite.BAND, false);
        }
        for (int k = 0; k < 2; k++) {
            for (int i = 0; i < built; i++) {
                float life = builtLife[i];
                float age = 1f - life;
                float h = builtHeight[i];
                double phase = 3 * builtPath[i] + k * Math.PI - 3 * time;
                vertex(i, 0.55f * h + 0.22f * h * age * (float) Math.cos(phase), 0.3f * age * (float) Math.sin(phase),
                        0.4f * width.floatValue() * widthCurve(life),
                        Colors.lerp(trailColor(life), gradient.argb(), 0.3f), 0.8f * alpha(life));
            }
            flush(frame, mesh, Mesh.Layer.ADDITIVE, Sprite.WHITE, true);
        }
        for (int i = 0; i < built; i++) {
            float life = builtLife[i];
            vertex(i, 0.55f * builtHeight[i], 0f, 2.2f * width.floatValue() * widthCurve(life), trailColor(life),
                    (0.4f + 0.6f * life) * alpha(life));
        }
        flush(frame, mesh, Mesh.Layer.ADDITIVE, Sprite.WHITE, true);
        int head = built - 1;
        headSprite(mesh, builtX[head], builtY[head] + 0.55f * builtHeight[head], builtZ[head],
                0.3f * builtHeight[head], color.argb());
    }

    /** A soft core with two lines winding around it in opposite colors, each led by a glowing head. */
    private void helix(EffectFrame frame, Mesh mesh, float time) {
        for (int i = 0; i < built; i++) {
            float life = builtLife[i];
            vertex(i, 0.5f * builtHeight[i], 0f, 0.3f * builtHeight[i] * Math.min(1f, widthCurve(life) + 0.2f),
                    trailColor(life), 0.12f * alpha(life));
        }
        flush(frame, mesh, Mesh.Layer.ADDITIVE, Sprite.BAND, false);
        for (int k = 0; k < 2; k++) {
            for (int i = 0; i < built; i++) {
                float life = builtLife[i];
                float spread = 0.6f + 0.4f * life;
                double phase = 2.4 * builtPath[i] + k * Math.PI - 2.4 * time;
                float h = builtHeight[i];
                int shade = k == 0 ? trailColor(life) : Colors.lerp(color.argb(), gradient.argb(), life);
                vertex(i, 0.5f * h + 0.46f * h * spread * (float) Math.cos(phase),
                        0.48f * spread * (float) Math.sin(phase), 0.75f * width.floatValue() * widthCurve(life), shade,
                        alpha(life));
            }
            int head = built - 1;
            double hx = strandX[head];
            double hy = strandY[head];
            double hz = strandZ[head];
            flush(frame, mesh, Mesh.Layer.ADDITIVE, Sprite.WHITE, true);
            headSprite(mesh, hx, hy, hz, 0.16f, k == 0 ? color.argb() : gradient.argb());
        }
    }

    /**
     * A sheet of soft horizontal bands filling the trail's height. With {@code shimmer}, bands brighten toward
     * the sheet's edges and ripple along the path at the given rates.
     */
    private void sheet(EffectFrame frame, Mesh mesh, int bands, Sprite sprite, Mesh.Layer layer, float time,
                       float strength, float pathRate, float timeRate, boolean shimmer) {
        for (int k = 0; k < bands; k++) {
            float v = (k + 0.5f) / bands;
            float edge = (2f * v - 1f) * (2f * v - 1f);
            for (int i = 0; i < built; i++) {
                float life = builtLife[i];
                float spread = 0.3f + 0.7f * Math.min(1f, widthCurve(life));
                float h = builtHeight[i];
                float a = strength * alpha(life);
                if (shimmer) {
                    a *= (0.55f + 0.45f * edge) * (0.7f + 0.3f * (float) Math.sin(pathRate * builtPath[i]
                            - timeRate * time + 0.9f * k));
                }
                vertex(i, h * (0.5f + (v - 0.5f) * spread), 0f, 2f * h / bands * spread, trailColor(life), a);
            }
            flush(frame, mesh, layer, sprite, false);
        }
    }

    /** Sets one point of the strand being built: height above the trail, offset sideways, width, color, alpha. */
    private void vertex(int i, float lift, float side, float strandWidthValue, int shade, float alpha) {
        strandX[i] = builtX[i] + sideX[i] * side;
        strandY[i] = builtY[i] + lift;
        strandZ[i] = builtZ[i] + sideZ[i] * side;
        strandWidth[i] = strandWidthValue;
        strandColor[i] = Colors.scaleAlpha(shade, Easing.clamp01(alpha));
    }

    /**
     * Sends the built strand to the mesh: faded near the camera, tapered over its oldest 18% when the width curve
     * tapers, and drawn as one soft strip or, for {@code glowLine}, as three layers of a glowing line.
     */
    private void flush(EffectFrame frame, Mesh mesh, Mesh.Layer layer, Sprite sprite, boolean glowLine) {
        double total = 0;
        for (int i = 1; i < built; i++) {
            total += distance(i - 1, i);
        }
        double taperLength = TAPER * total;
        boolean taper = tapered();
        double along = 0;
        for (int i = 0; i < built; i++) {
            if (i > 0) {
                along += distance(i - 1, i);
            }
            float w = strandWidth[i];
            int shade = strandColor[i];
            if (taper && along < taperLength) {
                float k = i == 0 ? 0f : Easing.smooth((float) (along / taperLength));
                w *= k;
                shade = Colors.scaleAlpha(shade, k);
            }
            double toCamera = Math.sqrt(frame.distanceSq(strandX[i], strandY[i], strandZ[i]));
            shade = Colors.scaleAlpha(shade, Easing.smooth((float) ((toCamera - 0.6) / 1.4)));
            mesh.ribbonPoint(strandX[i], strandY[i], strandZ[i], w, shade);
        }
        if (glowLine) {
            mesh.ribbonDraw(layer, sprite, 2.5f, 0.07f, 0f);
            mesh.ribbonDraw(layer, sprite, 1.25f, 0.3f, 0f);
            mesh.ribbonDraw(layer, sprite, 0.23f, 1f, 0.48f);
        } else {
            mesh.ribbonDraw(layer, sprite, 1f, 1f, 0f);
        }
        mesh.ribbonClear();
    }

    private double distance(int a, int b) {
        double dx = strandX[b] - strandX[a];
        double dy = strandY[b] - strandY[a];
        double dz = strandZ[b] - strandZ[a];
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private void headSprite(Mesh mesh, double x, double y, double z, float size, int shade) {
        mesh.sprite(Mesh.Layer.ADDITIVE, Sprite.GLOW, x, y, z, size, 0f, Colors.scaleAlpha(shade, 0.32f));
        mesh.sprite(Mesh.Layer.ADDITIVE, Sprite.GLOW, x, y, z, 0.32f * size, 0f, Colors.whiten(shade, 0.7f));
        if (bloom.isOn()) {
            mesh.sprite(Mesh.Layer.ADDITIVE, Sprite.BLOOM, x, y, z, 2.2f * size, 0f, Colors.scaleAlpha(shade, 0.12f));
        }
    }

    // ---- Trail particles

    /** Sheds particles over the ground covered this tick, from a cylinder around the body. */
    /** Trail particles along this tick's move; {@code scale} thins them out for other entities. */
    private void shed(double x, double y, double z, double prevX, double prevY, double prevZ, float bodyWidth,
                      float height, float scale) {
        double dx = x - prevX;
        double dy = y - prevY;
        double dz = z - prevZ;
        double moved = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (moved > 4) {
            moved = 0;
            dx = dy = dz = 0;
        }
        String name = style.get();
        float rate = name.equals("Glow") ? 8f : name.equals("Comet") ? 9f : name.equals("Helix") ? 6f
                : name.equals("Stardust") ? 12f : 4f;
        float density = particleDensity.floatValue();
        float expected = (float) (rate * moved + (name.equals("Stardust") ? 0.12f : 0f)) * density * scale;
        int count = (int) expected + (random.nextFloat() < expected - (int) expected ? 1 : 0);
        count = Math.min(count, 24);
        int cap = Math.round(140 + 260 * density);
        boolean comet = name.equals("Comet");
        for (int i = 0; i < count && particles.size() < cap; i++) {
            Particle particle = particles.spawn();
            if (particle == null) {
                return;
            }
            double along = random.nextDouble();
            double angle = random.nextDouble() * Math.PI * 2;
            double radius = 0.575 * bodyWidth * Math.sqrt(random.nextDouble());
            double px = prevX + dx * along + Math.cos(angle) * radius;
            double py = prevY + dy * along + height * (comet ? 0.55f : 0.5f)
                    + (random.nextDouble() - 0.5) * height * (comet ? 0.5f : 1f);
            double pz = prevZ + dz * along + Math.sin(angle) * radius;
            styleParticle(particle, name, (float) -dx, (float) -dz);
            particle.start(px, py, pz);
        }
    }

    private void styleParticle(Particle p, String name, float backX, float backZ) {
        float spread;
        float rise;
        float back = name.equals("Comet") ? 7f : name.equals("Stardust") ? 1.2f : 3f;
        float headAlpha = 0.9f;
        int start = Colors.scaleAlpha(color.argb(), headAlpha);
        int end = Colors.scaleAlpha(gradient.argb(), 0.25f);
        float pick = random.nextFloat();
        float spinRange = 3f;
        if (name.equals("Glow")) {
            p.sprite = pick < 0.72f ? Sprite.GLOW : Sprite.SPARK;
            p.halfSize = range(0.025f, 0.06f);
            p.life = range(0.45f, 0.95f);
            spread = 0.18f;
            rise = 0.45f;
            p.gravity = -0.35f;
            p.drag = 1.6f;
            p.turbulence = 0.4f;
            p.alphaCurve = AlphaCurve.FADE_IN_OUT;
            p.sizeCurve = SizeCurve.SHRINK;
        } else if (name.equals("Comet")) {
            p.sprite = pick < 0.6f ? Sprite.STREAK : pick < 0.85f ? Sprite.SPARK : Sprite.STAR;
            p.halfSize = range(0.018f, 0.038f);
            p.life = range(0.25f, 0.55f);
            spread = 0.9f;
            rise = 0.2f;
            p.gravity = 0.7f;
            p.drag = 1.8f;
            p.turbulence = 0.1f;
            p.alphaCurve = AlphaCurve.QUICK_FADE;
            p.sizeCurve = SizeCurve.SHRINK;
            end = Colors.scaleAlpha(Colors.lerp(color.argb(), gradient.argb(), 0.6f), 0.3f);
        } else if (name.equals("Helix")) {
            p.sprite = pick < 0.5f ? Sprite.DIAMOND : Sprite.GLOW;
            p.halfSize = range(0.02f, 0.045f);
            p.life = range(0.5f, 0.9f);
            spread = 0.45f * 1.2f;
            rise = 0.05f;
            p.gravity = -0.05f;
            p.drag = 1.4f;
            p.turbulence = 0.15f;
            p.swirl = 3.2f;
            p.alphaCurve = AlphaCurve.FADE_IN_OUT;
            p.sizeCurve = SizeCurve.POP;
        } else if (name.equals("Stardust")) {
            p.sprite = pick < 0.5f ? Sprite.STAR : pick < 0.75f ? Sprite.DIAMOND : Sprite.GLOW;
            p.halfSize = range(0.016f, 0.05f);
            p.life = range(0.8f, 1.7f);
            spread = 0.06f;
            rise = 0.02f;
            p.gravity = -0.03f;
            p.drag = 2.5f;
            p.turbulence = 0.15f;
            p.alphaCurve = AlphaCurve.HOLD_FADE;
            p.sizeCurve = SizeCurve.PULSE;
            spinRange = 1.2f;
            start = Colors.scaleAlpha(Colors.whiten(color.argb(), 0.35f), 0.95f);
            end = Colors.scaleAlpha(gradient.argb(), 0.35f);
        } else {
            p.sprite = name.equals("Ghost Echo")
                    ? (pick < 0.6f ? Sprite.DIAMOND : Sprite.GLOW)
                    : (pick < 0.7f ? Sprite.DISC : Sprite.GLOW);
            p.halfSize = range(0.02f, 0.045f);
            p.life = range(0.55f, 1f);
            spread = 0.06f;
            rise = 0.08f;
            p.gravity = -0.04f;
            p.drag = 2f;
            p.turbulence = 0.25f;
            p.alphaCurve = AlphaCurve.FADE_IN_OUT;
            p.sizeCurve = SizeCurve.SHRINK;
        }
        p.vx = (random.nextFloat() * 2f - 1f) * spread + back * backX;
        p.vy = (random.nextFloat() * 1.4f - 0.4f) * (name.equals("Helix") ? 0.45f : spread) + rise;
        p.vz = (random.nextFloat() * 2f - 1f) * spread + back * backZ;
        p.turbulencePhase = random.nextFloat() * 10f;
        p.rotation = random.nextFloat() * (float) (Math.PI * 2);
        p.spin = (random.nextFloat() * 2f - 1f) * spinRange;
        p.stretch = p.sprite == Sprite.STREAK ? 3f : p.sprite == Sprite.SPARK ? 1.6f : 1f;
        p.startColor = Colors.lerp(start, end, 0.35f * random.nextFloat());
        p.endColor = end;
        p.bloom = bloom.isOn();
    }

    private float range(float min, float max) {
        return min + (max - min) * random.nextFloat();
    }

    // ---- Ghost Echo

    /** Every Snapshot Interval, if you moved, freezes your current pose as a ghost. */
    private void captureGhost(EffectWorld world, PlayerState p) {
        float now = ticks * 0.05f;
        if (!p.alive) {
            ghosts.clear();
            return;
        }
        double dx = p.x - snapshotX;
        double dy = p.y - snapshotY;
        double dz = p.z - snapshotZ;
        double movedSq = dx * dx + dy * dy + dz * dz;
        if (ghostAnchored && movedSq > 64) {
            ghosts.clear();
            ghostAnchored = false;
        }
        if (!ghostAnchored) {
            ghostAnchored = true;
            lastSnapshot = now;
            snapshotX = p.x;
            snapshotY = p.y;
            snapshotZ = p.z;
            return;
        }
        if (now - lastSnapshot < snapshotInterval.floatValue() || movedSq < 0.04) {
            return;
        }
        Avatar avatar = world.avatar(p.entityId);
        if (avatar == null) {
            return;
        }
        lastSnapshot = now;
        snapshotX = p.x;
        snapshotY = p.y;
        snapshotZ = p.z;
        ghosts.addLast(new Ghost(avatar, p, now));
        while (ghosts.size() > maximumGhosts.intValue()) {
            ghosts.removeFirst();
        }
    }

    private void drawGhosts(EffectFrame frame, Mesh mesh) {
        float now = (ticks + frame.partialTicks) * 0.05f;
        float span = ghostLifetime.floatValue();
        for (Ghost ghost : ghosts) {
            if (frame.distanceSq(ghost.x, ghost.y, ghost.z) > GHOST_RANGE * GHOST_RANGE) {
                continue;
            }
            float t = Easing.clamp01((now - ghost.born) / span);
            float alpha = ghostOpacity.floatValue() * (ghostFade.is("Linear") ? 1f - t : Easing.smooth(1f - t));
            if (alpha <= 0f) {
                continue;
            }
            ghost.draw(mesh, ghostTint(now), alpha);
        }
    }

    /** The color a ghost's skin is multiplied by for the chosen material. */
    private int ghostTint(float now) {
        String material = ghostStyle.get();
        if (material.equals("Theme Tint")) {
            return Colors.lerp(Colors.WHITE, Colors.THEME_PRIMARY, 0.85f);
        }
        if (material.equals("Custom Tint")) {
            return Colors.lerp(Colors.WHITE, color.argb(), 0.85f);
        }
        if (material.equals("Hologram")) {
            float flicker = 0.72f + 0.28f * (float) Math.sin(1.6f * now * 20f);
            return Colors.scaleAlpha(Colors.lerp(Colors.WHITE, color.argb(), 0.5f), flicker);
        }
        if (material.equals("Silhouette")) {
            return color.argb() | 0xFF000000;
        }
        return Colors.WHITE;
    }

    /** A frozen copy of your pose: where each body part's box was, and how it was turned. */
    private static final class Ghost {
        private static final float PIXEL = 0.9375f / 16f;
        final Avatar avatar;
        final double x, y, z;
        final float born;
        private final double[] centerX = new double[6];
        private final double[] centerY = new double[6];
        private final double[] centerZ = new double[6];
        private final float[] partYaw = new float[6];
        private final float[] partPitch = new float[6];

        Ghost(Avatar avatar, PlayerState p, float born) {
            this.avatar = avatar;
            this.born = born;
            x = p.x;
            y = p.y;
            z = p.z;
            float swing = p.limbSwing * 0.6662f;
            float amount = Math.min(1f, p.limbSwingAmount);
            boolean sneak = p.sneaking;
            float bodyYaw = (float) Math.toRadians(p.bodyYaw);
            for (BodyPart part : BodyPart.values()) {
                int i = part.ordinal();
                // Pivot in model pixels, and the part's turn about it, as Minecraft's biped model poses them.
                float pivotX = 0f;
                float pivotY = 0f;
                float pivotZ = 0f;
                float pitch = 0f;
                float turn = 0f;
                switch (part) {
                    case HEAD:
                        pivotY = sneak ? 1f : 0f;
                        pitch = (float) Math.toRadians(p.pitch);
                        turn = (float) Math.toRadians(p.headYaw - p.bodyYaw);
                        break;
                    case BODY:
                        pitch = sneak ? 0.5f : 0f;
                        break;
                    case RIGHT_ARM:
                    case LEFT_ARM:
                        boolean right = part == BodyPart.RIGHT_ARM;
                        pivotX = right ? -5f : 5f;
                        pivotY = avatar.slim ? 2.5f : 2f;
                        pitch = (float) Math.cos(swing + (right ? Math.PI : 0)) * amount + (sneak ? 0.4f : 0f);
                        break;
                    default:
                        boolean rightLeg = part == BodyPart.RIGHT_LEG;
                        pivotX = rightLeg ? -1.9f : 1.9f;
                        pivotY = sneak ? 9f : 12f;
                        pivotZ = sneak ? 4f : 0f;
                        pitch = (float) Math.cos(swing + (rightLeg ? 0 : Math.PI)) * 1.4f * amount;
                        break;
                }
                // Turn the box center about the pivot: pitch about x, then the head's turn about y.
                float cx = part.boxX(avatar.slim) - pivotX;
                float cy = part.boxY - pivotY;
                float cz = 0f;
                float py = cy * (float) Math.cos(pitch) - cz * (float) Math.sin(pitch);
                float pz = cy * (float) Math.sin(pitch) + cz * (float) Math.cos(pitch);
                float tx = cx * (float) Math.cos(turn) + pz * (float) Math.sin(turn);
                float tz = -cx * (float) Math.sin(turn) + pz * (float) Math.cos(turn);
                float modelX = pivotX + tx;
                float modelY = pivotY + py;
                float modelZ = pivotZ + tz;
                // Model space has y down and x mirrored; it stands on y = 24 and faces the body yaw.
                double localX = -modelX * PIXEL;
                double localY = (24f - modelY) * PIXEL;
                double localZ = modelZ * PIXEL;
                double yawTurn = Math.PI - bodyYaw;
                double cos = Math.cos(yawTurn);
                double sin = Math.sin(yawTurn);
                centerX[i] = x + localX * cos + localZ * sin;
                centerY[i] = y + localY;
                centerZ[i] = z - localX * sin + localZ * cos;
                partYaw[i] = part == BodyPart.HEAD ? (float) Math.toRadians(p.headYaw) : bodyYaw;
                partPitch[i] = -pitch;
            }
        }

        void draw(Mesh mesh, int tint, float alpha) {
            int argb = Colors.scaleAlpha(tint, alpha);
            for (BodyPart part : BodyPart.values()) {
                int i = part.ordinal();
                mesh.part(avatar, part, centerX[i], centerY[i], centerZ[i], partYaw[i], partPitch[i], 0f, 0f, 1f, argb);
            }
        }
    }

    /**
     * A projectile's thin camera-facing ribbon, from the tail color to the head color; every style but Ribbon adds
     * light and shimmers in width.
     */
    private void projectileRibbon(Mesh mesh) {
        boolean animated = !style.is("Ribbon");
        double time = ticks * 0.05;
        for (int i = 0; i < built; i++) {
            float life = builtLife[i];
            int shade = Colors.scaleAlpha(trailColor(life), alpha(life));
            float strand = width.floatValue() * widthCurve(life);
            if (animated) {
                strand *= (float) ((1 + 0.075 * Math.sin(builtX[i] * 7 + builtY[i] * 3 + builtZ[i] * 5 - time * 1.7))
                        * (1 + 0.3 * life));
                shade = Colors.scaleAlpha(shade, life * life);
            }
            mesh.ribbonPoint(builtX[i], builtY[i], builtZ[i], strand, shade);
        }
        mesh.ribbonEnd(animated ? Mesh.Layer.ADDITIVE : Mesh.Layer.ALPHA, Sprite.BAND);
    }

    /** One entity's trail points, oldest first in a ring. */
    private static final class History {
        final double[] x = new double[CAPACITY];
        final double[] y = new double[CAPACITY];
        final double[] z = new double[CAPACITY];
        final float[] height = new float[CAPACITY];
        final float[] width = new float[CAPACITY];
        final int[] tick = new int[CAPACITY];
        final double[] path = new double[CAPACITY];
        int first;
        int length;
        double travelled;

        void clear() {
            first = 0;
            length = 0;
        }

        /** Drops points older than {@code maxAge} ticks. */
        void prune(int now, int maxAge) {
            while (length > 0 && now - tick[first] > maxAge) {
                first = (first + 1) % CAPACITY;
                length--;
            }
        }
    }
}
