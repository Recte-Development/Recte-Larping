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
import cc.recte.module.impl.effect.Sprite;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ColorSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Local weather around the camera: meteors streaking overhead, floating stardust, glowing rain or glowing snow.
 * It never touches the world's own weather. Meteors and raindrops are flights that may strike real surfaces;
 * dust and snow are sprites.
 */
public final class CelestialWeather extends EffectModule {
    private static final float TICK = ParticlePool.TICK_SECONDS;
    /** The reference client's budget at its default effects quality. */
    private static final int MAX_METEORS = 14;
    private static final int MAX_DROPS = 116;
    private static final int MAX_SPRITES = 348;
    private static final int FLIGHT_SLOTS = 256;
    private static final int TRAIL = 12;
    private static final int QUERIES_PER_TICK = 4;

    private final ModeSetting style = add(new ModeSetting("Style", "Local celestial atmosphere", "Meteor Shower",
            "Meteor Shower", "Stardust", "Astral Rain", "Glowing Snow"));
    private final NumberSetting density = add(new NumberSetting("Density", "Emission strength within the weather budget",
            1, 0.1, 4, 0.1));
    private final NumberSetting speed = add(new NumberSetting("Speed", "Flight and floating motion", 1, 0, 3, 0.1));
    private final NumberSetting size = add(new NumberSetting("Size", "Meteor cores, dust, droplets and snowflakes",
            1, 0.4, 2.5, 0.1));
    private final BooleanSetting themeColors = add(new BooleanSetting("Theme Colors", "Use the current theme palette",
            true));
    private final ColorSetting color = add(new ColorSetting("Color", "Celestial cores and dust", 0xFFD8EAFF));
    private final ColorSetting secondaryColor = add(new ColorSetting("Secondary Color", "Celestial tails and contact glow",
            0xFFA38BFF));
    private final BooleanSetting bloom = add(new BooleanSetting("Bloom", "Soft glow around cores and sprites", true));
    private final NumberSetting radius = add(new NumberSetting("Radius", "World-space emission region in blocks",
            28, 8, 48, 1));
    private final NumberSetting windStrength = add(new NumberSetting("Wind Strength", "Coherent horizontal drift",
            0.8, 0, 6, 0.1));
    private final BooleanSetting surfaceImpacts = add(new BooleanSetting("Surface Impacts",
            "Selected nearby flights contact actual block surfaces", true));
    private final NumberSetting renderDistance = add(new NumberSetting("Render Distance",
            "Fade celestial weather beyond this distance", 80, 24, 128, 4));
    private final ModeSetting dimensionFilter = add(new ModeSetting("Dimension Filter",
            "Choose where local weather appears", "Overworld", "Overworld", "All"));
    private final ModeSetting indoors = add(new ModeSetting("Indoors", "Fade weather when the camera is sheltered",
            "Fade", "Fade", "Allow"));

    private final Random random = new Random();
    private final ParticlePool sprites = new ParticlePool(1024);
    private final List<Flight> flights = new ArrayList<Flight>();
    private final List<Impact> impacts = new ArrayList<Impact>();
    private final double[] hit = new double[6];
    private boolean cameraKnown;
    private double cameraX, cameraY, cameraZ;
    private double anchorX, anchorY, anchorZ;
    private boolean anchored;
    private boolean exposed;
    private float fade;
    private float prevFade;
    private float emission;
    private int ticksSinceReset;
    private boolean prefilled;
    private int queryCursor;

    public CelestialWeather() {
        super("Celestial Weather", "Adds meteor showers, stardust and glowing rain and snow");
        color.visibleWhen(() -> !themeColors.isOn());
        secondaryColor.visibleWhen(() -> !themeColors.isOn());
        surfaceImpacts.visibleWhen(() -> style.is("Meteor Shower") || style.is("Astral Rain"));
        indoors.visibleWhen(() -> !style.is("Glowing Snow"));
        style.onChange(this::clear);
        dimensionFilter.onChange(this::clear);
        Runnable forgetHits = () -> {
            for (Flight flight : flights) {
                flight.forgetHit();
            }
        };
        speed.onChange(forgetHits);
        surfaceImpacts.onChange(forgetHits);
    }

    @Override
    public void clear() {
        sprites.clear();
        flights.clear();
        impacts.clear();
        anchored = false;
        fade = 0f;
        prevFade = 0f;
        emission = 0f;
        ticksSinceReset = 0;
        prefilled = false;
    }

    @Override
    public void tick(EffectWorld world) {
        PlayerState player = world.player();
        if (!player.alive) {
            clear();
            return;
        }
        double ax = cameraKnown ? cameraX : player.x;
        double ay = cameraKnown ? cameraY : player.y + player.eyeHeight;
        double az = cameraKnown ? cameraZ : player.z;
        if (anchored && sq(ax - anchorX) + sq(ay - anchorY) + sq(az - anchorZ) > 64 * 64) {
            clear();
        }
        if (dimensionFilter.is("Overworld") && !world.isOverworld()) {
            clear();
            return;
        }
        anchored = true;
        anchorX = ax;
        anchorY = ay;
        anchorZ = az;
        if (ticksSinceReset % 5 == 0) {
            exposed = indoors.is("Allow") || style.is("Glowing Snow") || world.canSeeSky(
                    (int) Math.floor(ax), (int) Math.floor(ay), (int) Math.floor(az));
        }
        ticksSinceReset++;
        prevFade = fade;
        fade += Math.max(-0.075f, Math.min(0.075f, (exposed ? 1f : 0f) - fade));
        float motion = speed.floatValue();
        sprites.tick(motion);
        for (Iterator<Impact> it = impacts.iterator(); it.hasNext(); ) {
            Impact impact = it.next();
            impact.age += TICK;
            if (impact.age >= impact.life) {
                it.remove();
            }
        }
        queryTerrain(world, motion);
        moveFlights(motion);
        emit(world);
    }

    // ---- Flights: meteors and raindrops.

    private void moveFlights(float motion) {
        float range = 1.3f * renderDistance.floatValue();
        for (Iterator<Flight> it = flights.iterator(); it.hasNext(); ) {
            Flight f = it.next();
            f.prevX = f.x;
            f.prevY = f.y;
            f.prevZ = f.z;
            f.age += TICK;
            f.x += f.vx * TICK * motion;
            f.y += f.vy * TICK * motion;
            f.z += f.vz * TICK * motion;
            if (f.hasHit && f.age >= f.impactAge) {
                impact(f);
                it.remove();
                continue;
            }
            if (f.meteor && !f.burstChecked && f.age >= 0.62f * f.life) {
                f.burstChecked = true;
                if (f.seed > 0.65f) {
                    burst(f);
                    f.life = Math.min(f.life, f.age + 0.28f);
                }
            }
            if (f.age >= f.life || sq(f.x - anchorX) + sq(f.y - anchorY) + sq(f.z - anchorZ) > range * range) {
                it.remove();
                continue;
            }
            if (f.meteor) {
                f.pushTrail();
            }
        }
    }

    /**
     * Looks ahead along up to four candidate flights a tick for the block surface they will strike, taking turns
     * across the flights so a dense field shares the work.
     */
    private void queryTerrain(EffectWorld world, float motion) {
        if (!surfaceImpacts.isOn() || motion <= 0f || flights.isEmpty()) {
            return;
        }
        int queries = 0;
        for (int visited = 0; visited < flights.size() && queries < QUERIES_PER_TICK; visited++) {
            queryCursor = queryCursor % flights.size();
            Flight f = flights.get(queryCursor++);
            if (!f.candidate || f.hasHit || f.horizon > f.age + 0.15f) {
                continue;
            }
            queries++;
            float flightSpeed = (float) Math.sqrt(f.vx * f.vx + f.vy * f.vy + f.vz * f.vz) * motion;
            float end = Math.min(f.life, f.age + 7.5f / flightSpeed);
            float ahead = (end - f.age) * motion;
            if (world.raycast(f.x, f.y, f.z, f.x + f.vx * ahead, f.y + f.vy * ahead, f.z + f.vz * ahead, hit)) {
                f.hasHit = true;
                f.hitX = hit[0];
                f.hitY = hit[1];
                f.hitZ = hit[2];
                f.normalX = (float) hit[3];
                f.normalY = (float) hit[4];
                f.normalZ = (float) hit[5];
                float travelled = (float) Math.sqrt(sq(hit[0] - f.x) + sq(hit[1] - f.y) + sq(hit[2] - f.z));
                f.impactAge = f.age + travelled / flightSpeed;
            }
            f.horizon = end;
        }
    }

    private void emit(EffectWorld world) {
        String name = style.get();
        float rate = density.floatValue() * (name.equals("Meteor Shower") ? 2.5f : name.equals("Stardust") ? 42f
                : name.equals("Astral Rain") ? 62f : 48f);
        emission = Math.min(8f, emission + rate * TICK * fade);
        int count = (int) emission;
        emission -= count;
        if (name.equals("Glowing Snow") && !prefilled && fade >= 1f) {
            prefilled = true;
            count += (int) Math.min(0.6f * MAX_SPRITES, 3f * rate);
        }
        for (int i = 0; i < count; i++) {
            if (name.equals("Meteor Shower")) {
                if (flights.size() >= Math.min(MAX_METEORS, FLIGHT_SLOTS)) {
                    return;
                }
                spawnMeteor();
            } else if (name.equals("Astral Rain")) {
                if (flights.size() >= Math.min(MAX_DROPS, FLIGHT_SLOTS)) {
                    return;
                }
                spawnDrop();
            } else {
                if (sprites.size() >= MAX_SPRITES) {
                    return;
                }
                if (name.equals("Stardust")) {
                    spawnDust();
                } else {
                    spawnSnow(world);
                }
            }
        }
    }

    /** Meteors share one heading, descending at 20 to 30 degrees, timed to cross over the camera. */
    private void spawnMeteor() {
        boolean candidate = surfaceImpacts.isOn() && random.nextFloat() < 0.23f;
        float heading = 0.65f + 0.17f * (random.nextFloat() - 0.5f);
        float wind = windStrength.floatValue();
        Flight f = new Flight(true, candidate);
        f.vx = (float) Math.cos(heading) * (18f + 7f * random.nextFloat()) + wind;
        f.vy = -8f - 4f * random.nextFloat();
        f.vz = (float) Math.sin(heading) * (18f + 7f * random.nextFloat()) + 0.4f * wind;
        float r = radius.floatValue();
        place(f, anchorX - 0.65 * f.vx, anchorY + (candidate ? 8 : Math.min(32f, 0.7f * r)), anchorZ - 0.65 * f.vz,
                candidate ? Math.min(12f, r) : r, candidate ? 8f : 18f);
        f.life = 1.6f + 1.8f * random.nextFloat();
        f.core = size.floatValue() * 0.055f * (0.65f + 0.7f * random.nextFloat());
        flights.add(f);
    }

    private void spawnDrop() {
        boolean candidate = surfaceImpacts.isOn() && random.nextFloat() < 0.16f;
        float wind = windStrength.floatValue();
        Flight f = new Flight(false, candidate);
        f.vx = 0.75f * wind;
        f.vy = -10f - 5f * random.nextFloat();
        f.vz = 0.3f * wind;
        float r = radius.floatValue();
        place(f, anchorX, anchorY + 9, anchorZ, candidate ? Math.min(12f, r) : r, 16f);
        f.life = 2.3f + 1.3f * random.nextFloat();
        f.core = size.floatValue() * 0.014f * (0.65f + 0.7f * random.nextFloat());
        flights.add(f);
    }

    /** Area-uniform over a ring from a fifth of the radius out, within a height span around the center. */
    private void place(Flight f, double x, double y, double z, float ringRadius, float span) {
        double angle = random.nextDouble() * Math.PI * 2;
        double distance = ringRadius * Math.sqrt(0.04 + 0.96 * random.nextDouble());
        f.x = f.prevX = x + Math.cos(angle) * distance;
        f.y = f.prevY = y + (random.nextDouble() - 0.5) * span;
        f.z = f.prevZ = z + Math.sin(angle) * distance;
        f.seed = random.nextFloat();
    }

    private void burst(Flight f) {
        for (int i = 0; i < 3; i++) {
            Particle p = sprites.spawn();
            if (p == null) {
                return;
            }
            p.sprite = Sprite.SPARK;
            p.stretch = 1.6f;
            p.halfSize = f.core * (0.65f + 0.35f * random.nextFloat());
            p.sizeCurve = SizeCurve.SHRINK;
            p.life = 0.25f + 0.3f * random.nextFloat();
            p.vx = 0.65f * f.vx + (random.nextFloat() * 2f - 1f) * 1.4f;
            p.vy = 0.65f * f.vy - 0.56f + 1.96f * random.nextFloat();
            p.vz = 0.65f * f.vz + (random.nextFloat() * 2f - 1f) * 1.4f;
            p.gravity = 2f;
            p.drag = 0.4f;
            p.alphaCurve = AlphaCurve.LINEAR;
            p.startColor = primary();
            p.endColor = Colors.withAlpha(secondary(), 0.55f);
            p.bloom = bloom.isOn();
            p.start(f.x, f.y, f.z);
        }
    }

    /** A flight strikes a surface: a ring spreading on it and two dots bouncing off. */
    private void impact(Flight f) {
        double x = f.hitX + f.normalX * 0.012;
        double y = f.hitY + f.normalY * 0.012;
        double z = f.hitZ + f.normalZ * 0.012;
        impacts.add(new Impact(x, y, z, f.normalX, f.normalY, f.normalZ,
                Math.max(0.12f, Math.min(0.45f, 7f * f.core))));
        float motion = speed.floatValue();
        for (int i = 0; i < 2; i++) {
            Particle p = sprites.spawn();
            if (p == null) {
                return;
            }
            p.sprite = Sprite.GLOW;
            p.life = 0.18f + 0.14f * random.nextFloat();
            p.halfSize = 0.025f + 0.02f * random.nextFloat();
            p.sizeCurve = SizeCurve.SHRINK;
            p.vx = (random.nextFloat() * 2f - 1f) * 0.35f * motion;
            p.vy = (0.06f + 0.49f * random.nextFloat()) * motion;
            p.vz = (random.nextFloat() * 2f - 1f) * 0.35f * motion;
            p.alphaCurve = AlphaCurve.HOLD_FADE;
            p.startColor = Colors.withAlpha(primary(), 0.5f);
            p.endColor = Colors.withAlpha(secondary(), 0.1f);
            p.bloom = bloom.isOn();
            p.start(x, y, z);
        }
    }

    // ---- Sprites: dust and snow.

    private void spawnDust() {
        Particle p = sprites.spawn();
        if (p == null) {
            return;
        }
        float r = radius.floatValue();
        boolean near = random.nextFloat() < 0.22f;
        float ringRadius = near ? Math.min(3f, 0.16f * r) : r;
        float span = near ? 4f : Math.min(20f, r);
        p.sprite = random.nextFloat() < 0.2f ? Sprite.STAR : Sprite.GLOW;
        p.life = 3f + 3f * random.nextFloat();
        p.halfSize = size.floatValue() * (0.022f + 0.048f * random.nextFloat());
        p.sizeCurve = SizeCurve.PULSE;
        p.rotation = random.nextFloat() * (float) (Math.PI * 2);
        float wind = windStrength.floatValue();
        p.vx = 0.12f * wind;
        p.vz = 0.05f * wind;
        float u = random.nextFloat();
        p.wobblePhase = random.nextFloat() * (float) (Math.PI * 2);
        p.wobbleRate = (float) (Math.PI * 2) / (4f + 4f * u);
        p.wobbleUp = 0.35f + 0.5f * u;
        p.wobbleSide = 0.4f + u;
        float tint = random.nextFloat();
        int start = Colors.withAlpha(Colors.lerp(primary(), secondary(), tint), 0.4f + 0.5f * tint);
        int end = Colors.withAlpha(secondary(), 0.55f);
        p.startColor = Colors.lerp(start, end, 0.35f * random.nextFloat());
        p.endColor = end;
        p.alphaCurve = AlphaCurve.FADE_IN_OUT;
        p.bloom = bloom.isOn();
        startInRing(p, anchorX, anchorY, anchorZ, ringRadius, span);
    }

    /** Snowflakes in near, middle and far bands; never under a roof, and gone where they would land. */
    private void spawnSnow(EffectWorld world) {
        float r = radius.floatValue();
        float band = random.nextFloat();
        boolean near = band < 0.06f;
        boolean middle = !near && band < 0.32f;
        float ringRadius = near ? Math.min(4f, 0.2f * r) : middle ? Math.min(9f, 0.4f * r) : r;
        double centerY = anchorY + (near ? 1 : middle ? 3 : 7);
        float span = near ? 4f : middle ? 12f : 22f;
        float sizeFactor = near ? 2.6f : middle ? 1.2f : 1f;
        double angle = random.nextDouble() * Math.PI * 2;
        double distance = ringRadius * Math.sqrt(0.04 + 0.96 * random.nextDouble());
        double x = anchorX + Math.cos(angle) * distance;
        double y = centerY + (random.nextDouble() - 0.5) * span;
        double z = anchorZ + Math.sin(angle) * distance;
        int ground = world.surfaceY((int) Math.floor(x), (int) Math.floor(z));
        if (ground != Integer.MIN_VALUE && y < ground + 0.25) {
            return;
        }
        Particle p = sprites.spawn();
        if (p == null) {
            return;
        }
        float u = random.nextFloat();
        float fall = 0.55f + 0.55f * random.nextFloat();
        float wind = windStrength.floatValue();
        float motion = speed.floatValue();
        p.life = 6f + 6f * random.nextFloat();
        if (fall * motion > 0.05f) {
            int landing = world.surfaceY((int) Math.floor(x + 0.35f * wind * motion * p.life),
                    (int) Math.floor(z + 0.15f * wind * motion * p.life));
            if (landing != Integer.MIN_VALUE) {
                p.life = Math.min(p.life, Math.max(0.4f, (float) (y - landing) / (fall * motion)));
            }
        }
        p.vx = 0.35f * wind;
        p.vy = -fall;
        p.vz = 0.15f * wind;
        p.turbulence = 0.12f;
        p.turbulencePhase = random.nextFloat() * 10f;
        p.wobblePhase = random.nextFloat() * (float) (Math.PI * 2);
        p.wobbleRate = (float) (Math.PI * 2) / (3f + 3.5f * random.nextFloat());
        p.wobbleSide = 0.2f + 0.45f * random.nextFloat();
        p.wobbleUp = 0.06f;
        p.halfSize = size.floatValue() * (0.02f + 0.032f * u) * sizeFactor;
        boolean star = !near && random.nextFloat() < 0.12f;
        p.sprite = star ? Sprite.STAR : Sprite.GLOW;
        p.sizeCurve = star ? SizeCurve.PULSE : SizeCurve.CONSTANT;
        p.rotation = random.nextFloat() * (float) (Math.PI * 2);
        float shade = random.nextFloat();
        int start = Colors.withAlpha(Colors.lerp(primary(), Colors.WHITE, 0.35f + 0.3f * shade),
                near ? 0.28f : 0.55f + 0.4f * random.nextFloat());
        int end = Colors.withAlpha(secondary(), near ? 0.12f : 0.35f);
        p.startColor = Colors.lerp(start, end, 0.35f * random.nextFloat());
        p.endColor = end;
        p.alphaCurve = AlphaCurve.HOLD_FADE;
        p.bloom = bloom.isOn();
        p.start(x, y, z);
    }

    private void startInRing(Particle p, double x, double y, double z, float ringRadius, float span) {
        double angle = random.nextDouble() * Math.PI * 2;
        double distance = ringRadius * Math.sqrt(0.04 + 0.96 * random.nextDouble());
        p.start(x + Math.cos(angle) * distance, y + (random.nextDouble() - 0.5) * span, z + Math.sin(angle) * distance);
    }

    private int primary() {
        return themeColors.isOn() ? Colors.THEME_PRIMARY : color.argb();
    }

    private int secondary() {
        return themeColors.isOn() ? Colors.THEME_SECONDARY : secondaryColor.argb();
    }

    // ---- Drawing

    @Override
    public void render(EffectFrame frame, Mesh mesh) {
        cameraX = frame.cameraX;
        cameraY = frame.cameraY;
        cameraZ = frame.cameraZ;
        cameraKnown = true;
        float range = renderDistance.floatValue();
        sprites.render(frame, mesh, range);
        float partial = Easing.clamp01(frame.partialTicks);
        float frameFade = prevFade + (fade - prevFade) * partial;
        int primary = primary();
        int secondary = secondary();
        for (Flight f : flights) {
            double x = f.prevX + (f.x - f.prevX) * partial;
            double y = f.prevY + (f.y - f.prevY) * partial;
            double z = f.prevZ + (f.z - f.prevZ) * partial;
            float distance = (float) Math.sqrt(frame.distanceSq(x, y, z));
            float age = Math.max(0f, f.age - TICK + TICK * partial);
            float alpha = Easing.smooth(age / 0.22f) * Easing.smooth((f.life - age) / 0.45f)
                    * Easing.smooth((range - distance) / Math.max(2f, 0.18f * range)) * frameFade;
            if (alpha < 0.005f) {
                continue;
            }
            if (f.meteor) {
                drawMeteor(mesh, f, x, y, z, alpha, primary, secondary);
            } else {
                drawDrop(mesh, f, x, y, z, alpha, primary, secondary);
            }
        }
        for (Impact impact : impacts) {
            float t = Easing.clamp01((impact.age + TICK * partial) / impact.life);
            float ring = impact.maxRadius * Easing.out(t, 3f);
            int shade = Colors.scaleAlpha(Colors.lerp(Colors.withAlpha(primary, 0.5f), Colors.withAlpha(secondary, 0.1f), t),
                    AlphaCurve.HOLD_FADE.at(t));
            mesh.arc(Mesh.Layer.ADDITIVE, Sprite.RING, impact.x, impact.y, impact.z, impact.ax, impact.ay, impact.az,
                    impact.bx, impact.by, impact.bz, ring, 0.03f, 0f, (float) (Math.PI * 2), 64, shade);
        }
    }

    /** A head glow and a tail through the meteor's last twelve positions, thinning and fading to its end. */
    private void drawMeteor(Mesh mesh, Flight f, double x, double y, double z, float alpha, int primary, int secondary) {
        int head = Colors.scaleAlpha(Colors.lerp(primary, Colors.WHITE, 0.55f), 0.95f * alpha);
        int tail = Colors.scaleAlpha(secondary, 0.6f * alpha);
        int points = f.trailLength + 1;
        for (int i = 0; i < points; i++) {
            float along = points > 1 ? 1f - (float) i / (points - 1) : 1f;
            double px = i == 0 ? x : f.trailX(i - 1);
            double py = i == 0 ? y : f.trailY(i - 1);
            double pz = i == 0 ? z : f.trailZ(i - 1);
            mesh.ribbonPoint(px, py, pz, f.core * (0.08f + 0.92f * along),
                    Colors.scaleAlpha(Colors.lerp(tail, head, along), along));
        }
        mesh.ribbonDraw(Mesh.Layer.ADDITIVE, Sprite.WHITE, 3f, 0.15f, 0f);
        mesh.ribbonDraw(Mesh.Layer.ADDITIVE, Sprite.WHITE, 1f, 1f, 0f);
        mesh.ribbonDraw(Mesh.Layer.ADDITIVE, Sprite.WHITE, 0.26f, 1f, 0.75f);
        mesh.ribbonClear();
        mesh.sprite(Mesh.Layer.ADDITIVE, Sprite.GLOW, x, y, z, 1.5f * f.core, 0f, head);
        if (bloom.isOn()) {
            mesh.sprite(Mesh.Layer.ADDITIVE, Sprite.BLOOM, x, y, z, 4f * f.core, 0f, Colors.scaleAlpha(head, 0.3f));
        }
    }

    /** A short streak behind the drop along its fall, from a lit head to a clear tail. */
    private void drawDrop(Mesh mesh, Flight f, double x, double y, double z, float alpha, int primary, int secondary) {
        int head = Colors.scaleAlpha(Colors.lerp(primary, Colors.WHITE, 0.18f), 0.6f * alpha);
        int tail = Colors.scaleAlpha(secondary, 0.3f * alpha) & 0x00FFFFFF;
        float back = 0.045f + 0.025f * f.seed;
        double tx = x - f.vx * back;
        double ty = y - f.vy * back;
        double tz = z - f.vz * back;
        mesh.line(Mesh.Layer.ADDITIVE, Sprite.WHITE, x, y, z, tx, ty, tz, 3f * f.core, 0.6f * f.core,
                Colors.scaleAlpha(head, 0.15f), tail);
        mesh.line(Mesh.Layer.ADDITIVE, Sprite.WHITE, x, y, z, tx, ty, tz, f.core, 0.2f * f.core, head, tail);
    }

    private static double sq(double x) {
        return x * x;
    }

    /** A meteor or raindrop on a straight path, maybe bound for a surface. */
    private static final class Flight {
        final boolean meteor;
        final boolean candidate;
        double x, y, z;
        double prevX, prevY, prevZ;
        float vx, vy, vz;
        float age;
        float life;
        float core;
        float seed;
        boolean burstChecked;
        boolean hasHit;
        double hitX, hitY, hitZ;
        float normalX, normalY, normalZ;
        float impactAge;
        /** How far ahead, in seconds of age, the terrain has been checked. */
        float horizon;
        private final double[] trail = new double[TRAIL * 3];
        private int trailStart;
        int trailLength;

        Flight(boolean meteor, boolean candidate) {
            this.meteor = meteor;
            this.candidate = candidate;
        }

        void forgetHit() {
            hasHit = false;
            horizon = 0f;
        }

        /** The position before this tick's move becomes the newest trail point. */
        void pushTrail() {
            trailStart = (trailStart + TRAIL - 1) % TRAIL;
            trail[trailStart * 3] = prevX;
            trail[trailStart * 3 + 1] = prevY;
            trail[trailStart * 3 + 2] = prevZ;
            trailLength = Math.min(TRAIL, trailLength + 1);
        }

        /** Trail point i, newest first. */
        double trailX(int i) {
            return trail[((trailStart + i) % TRAIL) * 3];
        }

        double trailY(int i) {
            return trail[((trailStart + i) % TRAIL) * 3 + 1];
        }

        double trailZ(int i) {
            return trail[((trailStart + i) % TRAIL) * 3 + 2];
        }
    }

    /** A ring of light spreading on the surface a flight struck. */
    private static final class Impact {
        final double x, y, z;
        final float ax, ay, az;
        final float bx, by, bz;
        final float maxRadius;
        final float life = 0.42f;
        float age;

        Impact(double x, double y, double z, float nx, float ny, float nz, float maxRadius) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.maxRadius = maxRadius;
            // Two axes across the surface: the normal crossed with up (or east, for floors), then with that.
            float tx = Math.abs(ny) < 0.9f ? 0f : 1f;
            float ty = 1f - tx;
            float cx = -nz * ty;
            float cy = nz * tx;
            float cz = nx * ty - ny * tx;
            float length = (float) Math.sqrt(cx * cx + cy * cy + cz * cz);
            ax = cx / length;
            ay = cy / length;
            az = cz / length;
            bx = ny * az - nz * ay;
            by = nz * ax - nx * az;
            bz = nx * ay - ny * ax;
        }
    }
}
