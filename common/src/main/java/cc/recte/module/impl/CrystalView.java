package cc.recte.module.impl;

import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.chams.CrystalQuads;
import cc.recte.module.impl.chams.ScreenShader;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ColorSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;
import cc.recte.theme.Colors;
import cc.recte.theme.Theme;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Shader end crystals with spawn and pop effects. Each frame a version calls {@link #beginFrame}, {@link #track} for
 * every end crystal in the world and {@link #endFrame}; it hides the vanilla model where {@link #hidesModel} says,
 * draws {@link #drawShapes} and {@link #drawPops} with the crystal shaders, and the vanilla model's cubes with the
 * skin shader for each of {@link #drawSkins}. Pops come from crystals vanishing near the player and from explosion
 * packets arriving at a crystal ({@link #explosion}).
 */
public final class CrystalView extends Module {
    public static final List<String> SHAPES = Arrays.asList("Prism Gem", "Plasma Orb", "Neon Cage", "Void Core");
    public static final List<String> SKINS = Arrays.asList("Prismatic", "Electric", "Inferno");
    /** Squared distance from the player within which a vanished crystal counts as destroyed. */
    private static final double POP_RANGE_SQ = 128 * 128;
    private static final double MATCH_RANGE_SQ = 1;
    private static final double NEAR_CRYSTAL_SQ = 2.5 * 2.5;
    private static final long SECOND = 1_000_000_000L;
    private static final long START = System.nanoTime();

    private static CrystalView instance;

    private final ModeSetting style = add(new ModeSetting("Style",
            "Shapes replace the crystal model; the other styles shade the vanilla model", "Prism Gem",
            "Prism Gem", "Plasma Orb", "Neon Cage", "Void Core", "Prismatic", "Electric", "Inferno"));
    private final ModeSetting colorMode = add(new ModeSetting("Color Mode", "Crystal palette", "Theme",
            "Theme", "Custom", "Chroma"));
    private final ColorSetting color = add(new ColorSetting("Color", "Main crystal color", 0xFF7AA2F7));
    private final ColorSetting secondColor = add(new ColorSetting("Second Color", "Shading and depth color",
            0xFF3D59A1));
    private final NumberSetting size = add(new NumberSetting("Size", "Shape size", 1, 0.5, 1.6, 0.05));
    private final NumberSetting glow = add(new NumberSetting("Glow", "Halo and shell brightness", 1, 0, 2, 0.05));
    private final NumberSetting spinSpeed = add(new NumberSetting("Spin Speed", "Shape rotation speed",
            1, 0, 4, 0.1));
    private final BooleanSetting bob = add(new BooleanSetting("Bob", "Float up and down like the vanilla crystal",
            true));
    private final BooleanSetting spawnAnimation = add(new BooleanSetting("Spawn Animation",
            "New crystals grow in instead of appearing at full size", true));
    private final BooleanSetting popEffect = add(new BooleanSetting("Pop Effect",
            "Show an effect when a crystal is destroyed", true));
    private final ModeSetting popStyle = add(new ModeSetting("Pop Style",
            "Afterimage fades the crystal out; Explosion adds a burst", "Afterimage", "Afterimage", "Explosion"));
    private final NumberSetting popDuration = add(new NumberSetting("Pop Duration", "Pop effect length in seconds",
            0.7, 0.3, 1.5, 0.05).suffix("s"));
    private final NumberSetting popSize = add(new NumberSetting("Pop Size", "Explosion burst size", 1, 0.5, 2, 0.05));
    private final BooleanSetting groundRing = add(new BooleanSetting("Ground Ring",
            "A ring on the ground under the burst", true));
    private final ModeSetting popSound = add(new ModeSetting("Pop Sound", "Sound when a crystal pops", "Shatter",
            "None", "Shatter", "Crystal", "Glass", "Kill Pop", "Chime", "Amethyst"));
    private final NumberSetting volume = add(new NumberSetting("Volume", "Pop sound volume", 1, 0.1, 2, 0.05));
    private final BooleanSetting muteVanillaBoom = add(new BooleanSetting("Mute Vanilla Boom",
            "Silence the explosion sound of a crystal you can see", false));
    private final BooleanSetting throughWalls = add(new BooleanSetting("Through Walls",
            "Draw crystals over terrain", false));
    private final BooleanSetting hideVanillaParticles = add(new BooleanSetting("Hide Vanilla Particles",
            "Hide explosion particles where a crystal popped", true));

    private final Map<Integer, Tracked> tracked = new HashMap<Integer, Tracked>();
    private final List<double[]> explosions = new ArrayList<double[]>();
    private final List<Pop> pops = new ArrayList<Pop>();
    private final List<Afterimage> afterimages = new ArrayList<Afterimage>();
    private Object world;
    /** Crystals already there when the effect starts appear at once instead of growing in. */
    private boolean fresh = true;
    private String unavailable = "";

    public CrystalView() {
        super("Crystal View", "Shader end crystals with spawn and pop effects", Category.COSMETICS);
        for (String old : new String[] {"Energy Edges", "Hologram", "Glint", "Frost", "Pulse", "Digital", "Void"}) {
            style.aliasOption(old, "Electric");
        }
        style.aliasOption("Galaxy", "Prismatic").aliasOption("Aurora", "Prismatic").aliasOption("Molten", "Inferno");
        color.visibleWhen(() -> colorMode.is("Custom"));
        secondColor.visibleWhen(() -> colorMode.is("Custom"));
        size.visibleWhen(this::shapeStyle);
        spinSpeed.visibleWhen(this::shapeStyle);
        bob.visibleWhen(this::shapeStyle);
        popStyle.visibleWhen(popEffect::isOn);
        popDuration.visibleWhen(popEffect::isOn);
        popSize.visibleWhen(() -> popEffect.isOn() && popStyle.is("Explosion"));
        groundRing.visibleWhen(() -> popEffect.isOn() && popStyle.is("Explosion"));
        volume.visibleWhen(() -> !popSound.is("None"));
        instance = this;
    }

    /** The registered module while it is enabled, else null. */
    public static CrystalView enabled() {
        CrystalView module = instance;
        return module != null && module.isEnabled() ? module : null;
    }

    @Override
    protected void onEnable() {
        clear();
    }

    @Override
    protected void onDisable() {
        clear();
    }

    /** Forgets every crystal and effect, for a new world or a resource reload. */
    public void clear() {
        tracked.clear();
        explosions.clear();
        pops.clear();
        afterimages.clear();
        fresh = true;
    }

    @Override
    public String status() {
        if (!unavailable.isEmpty()) {
            return unavailable;
        }
        String file = importedSound();
        return file == null ? "" : "The " + popSound.get() + " pop sound needs imported/" + file
                + ", which Recte cannot load yet";
    }

    /**
     * The file under {@code <config>/imported/} the chosen pop sound plays, or null for none or a vanilla sound.
     * Recte does not ship these: their terms do not cover redistribution.
     */
    private String importedSound() {
        switch (popSound.get()) {
            case "Shatter":
                return "sounds/crystal/shatter.ogg";
            case "Kill Pop":
                return "sounds/crystal/burst.ogg";
            case "Crystal":
                return "sounds/hit/clarity_crystal.ogg";
            case "Glass":
                return "sounds/hit/clarity_glass2.ogg";
            default:
                return null;
        }
    }

    /** Called by a version that cannot draw the effect, or cannot play the pop sound, with the reason. */
    public void unavailable(String reason) {
        unavailable = reason;
    }

    /** Shapes replace the vanilla model; the other styles shade it. */
    public boolean shapeStyle() {
        return SHAPES.contains(style.get());
    }

    /** The style's place in its group, the shaders' {@code CRYSTAL_VARIANT}. */
    public int variant() {
        int shape = SHAPES.indexOf(style.get());
        return shape >= 0 ? shape : SKINS.indexOf(style.get());
    }

    public String popSound() {
        return popSound.get();
    }

    public boolean mutesVanillaBoom() {
        return muteVanillaBoom.isOn();
    }

    public boolean drawsThroughWalls() {
        return throughWalls.isOn();
    }

    public boolean hidesVanillaParticles() {
        return hideVanillaParticles.isOn();
    }

    /**
     * Starts a frame: every crystal counts as gone until {@link #track} sees it again. A new world starts over, so
     * the old world's crystals do not pop.
     */
    public void beginFrame(Object world) {
        if (world != this.world) {
            clear();
            this.world = world;
        }
        for (Tracked crystal : tracked.values()) {
            crystal.seen = false;
        }
    }

    /**
     * A crystal in the world this frame, at its interpolated position, with its age in ticks. Versions leave out
     * crystals already removed, so a removal pops a crystal once, when its record goes unseen.
     */
    public void track(int id, Object entity, double x, double y, double z, float age, long now) {
        Tracked crystal = tracked.get(id);
        if (crystal == null || crystal.entity != entity) {
            crystal = new Tracked(entity, now, !fresh && spawnAnimation.isOn(), id);
            tracked.put(id, crystal);
        }
        crystal.seen = true;
        crystal.x = x;
        crystal.y = y;
        crystal.z = z;
        crystal.age = age;
        crystal.centerY = y + 1.2 + bobHeight(age);
        crystal.spin = (float) (age * 0.0523599 * spinSpeed.get() + crystal.seed * 6.2832);
        if (crystal.popped && now - crystal.popTime > 450_000_000L) {
            crystal.popped = false;
        }
    }

    private double bobHeight(float age) {
        if (!bob.isOn()) {
            return 0.2;
        }
        double wave = Math.sin(0.2 * age) / 2 + 0.5;
        return (wave * wave + wave) * 0.4 * 0.55;
    }

    /** An explosion packet; it pops the crystal it went off at, if any, when the frame ends. */
    public void explosion(double x, double y, double z, long now) {
        explosions.add(new double[] {x, y, z, now});
    }

    /**
     * Ends the frame: explosions pop the crystals they hit, crystals that vanished within 128 blocks of the player
     * pop unless they were only unloaded, and old effects expire. Pop sounds go to {@code sounds}.
     */
    public void endFrame(long now, double playerX, double playerY, double playerZ, Removals removals,
                         PopSounds sounds) {
        fresh = false;
        for (double[] explosion : explosions) {
            if (!absorb(explosion)) {
                Tracked hit = nearestUnpopped(explosion);
                if (hit != null) {
                    pop(hit, now, true, sounds);
                }
            }
        }
        explosions.clear();
        for (Iterator<Tracked> it = tracked.values().iterator(); it.hasNext(); ) {
            Tracked crystal = it.next();
            if (crystal.seen) {
                continue;
            }
            double dx = crystal.x - playerX;
            double dy = crystal.y - playerY;
            double dz = crystal.z - playerZ;
            if (!crystal.popped && !removals.unloaded(crystal.entity)
                    && dx * dx + dy * dy + dz * dz < POP_RANGE_SQ) {
                pop(crystal, now, false, sounds);
            }
            it.remove();
        }
        long effectNanos = (long) (popLength() * SECOND);
        for (Iterator<Afterimage> it = afterimages.iterator(); it.hasNext(); ) {
            if (now - it.next().nanos > effectNanos) {
                it.remove();
            }
        }
        for (Iterator<Pop> it = pops.iterator(); it.hasNext(); ) {
            if (now - it.next().nanos > SECOND) {
                it.remove();
            }
        }
    }

    /** A pop that a removal already recorded takes the explosion that caused it. */
    private boolean absorb(double[] explosion) {
        Pop nearest = null;
        double best = MATCH_RANGE_SQ;
        for (Pop pop : pops) {
            double distance = distanceSq(pop.x, pop.y, pop.z, explosion);
            if (!pop.matched && pop.nanos <= explosion[3] + 50_000_000L && distance < best) {
                nearest = pop;
                best = distance;
            }
        }
        if (nearest != null) {
            nearest.matched = true;
        }
        return nearest != null;
    }

    private Tracked nearestUnpopped(double[] explosion) {
        Tracked nearest = null;
        double best = MATCH_RANGE_SQ;
        for (Tracked crystal : tracked.values()) {
            double distance = distanceSq(crystal.x, crystal.y, crystal.z, explosion);
            if (!crystal.popped && crystal.firstSeen <= explosion[3] && distance < best) {
                nearest = crystal;
                best = distance;
            }
        }
        return nearest;
    }

    private void pop(Tracked crystal, long now, boolean matched, PopSounds sounds) {
        crystal.popped = true;
        crystal.popTime = now;
        pops.add(new Pop(crystal.x, crystal.y, crystal.z, now, matched));
        if (popEffect.isOn()) {
            afterimages.add(new Afterimage(crystal, now));
        }
        if (!popSound.is("None") && importedSound() == null) {
            sounds.play(popSound.get(), crystal.x, crystal.y, crystal.z, volume.floatValue(),
                    (float) (0.94 + 0.12 * Math.random()));
        }
    }

    /** Whether the vanilla model of the crystal with this entity id is replaced by a shape. */
    public boolean hidesModel(int id) {
        Tracked crystal = tracked.get(id);
        return shapeStyle() && crystal != null && !crystal.popped;
    }

    /** Within 2.5 blocks of a crystal, or of a pop in the last 0.8 s: where vanilla explosion effects are hidden. */
    public boolean nearCrystal(double x, double y, double z, long now) {
        double[] point = {x, y, z};
        for (Tracked crystal : tracked.values()) {
            if (distanceSq(crystal.x, crystal.y, crystal.z, point) < NEAR_CRYSTAL_SQ) {
                return true;
            }
        }
        for (Pop pop : pops) {
            if (now - pop.nanos < 800_000_000L && distanceSq(pop.x, pop.y, pop.z, point) < NEAR_CRYSTAL_SQ) {
                return true;
            }
        }
        return false;
    }

    /**
     * Writes the shape quads of live crystals and shape afterimages, facing the camera along its right and up
     * vectors; positions are relative to the camera.
     */
    public void drawShapes(CrystalQuads out, long now, double cameraX, double cameraY, double cameraZ,
                           float[] right, float[] up) {
        if (!shapeStyle()) {
            return;
        }
        float shapeSize = size.floatValue();
        for (Tracked crystal : tracked.values()) {
            if (crystal.popped) {
                continue;
            }
            float t = (now - crystal.spawnStart) / 1e9f;
            float grow = easeOutBack(t / 0.35f);
            shapeQuad(out, crystal.x - cameraX, crystal.centerY - cameraY, crystal.z - cameraZ,
                    0.95f * shapeSize * Math.max(grow, 1), crystal.spin, 0, shapeSize * grow,
                    clamp01(t / 0.18f), crystal.seed, right, up);
        }
        boolean explosion = popStyle.is("Explosion");
        float length = popLength();
        for (Afterimage image : afterimages) {
            float age = (now - image.nanos) / 1e9f;
            float u;
            float scale;
            float lift = 0;
            float spin = image.spin;
            float mix;
            float alpha;
            if (explosion) {
                u = clamp01(age / (0.4f * length));
                scale = shapeSize * (1 + 0.22f * u);
                spin += 2 * u;
                mix = u;
                alpha = 1 - u * u;
            } else {
                u = clamp01(age / length);
                float e = 1 - (1 - u) * (1 - u);
                scale = shapeSize * (1 + 0.12f * e);
                lift = 0.15f * e;
                mix = -Math.max(0.35f, e);
                alpha = (1 - u) * (1 - u);
            }
            if (alpha > 0) {
                shapeQuad(out, image.x - cameraX, image.centerY + lift - cameraY, image.z - cameraZ, 0.95f * scale,
                        spin, mix, scale, alpha, image.seed, right, up);
            }
        }
    }

    /**
     * Writes the burst and ground ring of every explosion-style pop: a camera-facing quad and a flat one on the
     * ground, both in the pop shader's -1..1 corner coordinates.
     */
    public void drawPops(CrystalQuads out, long now, double cameraX, double cameraY, double cameraZ, float[] right,
                         float[] up) {
        if (!popStyle.is("Explosion")) {
            return;
        }
        float length = popLength();
        for (Afterimage image : afterimages) {
            float t = clamp01((now - image.nanos) / 1e9f / length);
            float spread = size.floatValue() * popSize.floatValue();
            float x = (float) (image.x - cameraX);
            float y = (float) (image.centerY - cameraY);
            float z = (float) (image.z - cameraZ);
            for (int corner = 0; corner < 4; corner++) {
                float sx = corner == 0 || corner == 3 ? -1 : 1;
                float sy = corner < 2 ? -1 : 1;
                float ox = (right[0] * sx + up[0] * sy) * 3.2f * spread;
                float oy = (right[1] * sx + up[1] * sy) * 3.2f * spread;
                float oz = (right[2] * sx + up[2] * sy) * 3.2f * spread;
                out.vertex(x + ox, y + oy, z + oz, 0xFFFFFFFF, sx, sy, t, image.seed);
            }
            if (groundRing.isOn()) {
                float ground = (float) (image.y + 0.03 - cameraY);
                for (int corner = 0; corner < 4; corner++) {
                    float sx = corner == 0 || corner == 3 ? -1 : 1;
                    float sy = corner < 2 ? -1 : 1;
                    out.vertex(x + 3.5f * spread * sx, ground, z + 3.5f * spread * sy, 0xFFFFFFFF, sx, sy, t,
                            1 + image.seed);
                }
            }
        }
    }

    /**
     * Passes every vanilla-model shell to draw for the skin styles: live crystals as they grow in, and afterimages
     * at the age they popped, fading and swelling.
     */
    public void drawSkins(long now, SkinDraws out) {
        if (shapeStyle()) {
            return;
        }
        float brightness = Math.max(0.2f, glow.floatValue());
        for (Tracked crystal : tracked.values()) {
            if (!crystal.popped) {
                float k = clamp01((now - crystal.spawnStart) / 1e9f / 0.25f) * brightness;
                if (k > 0.002f) {
                    out.skin(crystal.x, crystal.y, crystal.z, crystal.age, k, 1.012f, crystal.seed);
                }
            }
        }
        boolean explosion = popStyle.is("Explosion");
        float length = popLength();
        for (Afterimage image : afterimages) {
            float u = clamp01((now - image.nanos) / 1e9f / (explosion ? 0.45f * length : length));
            float e = 1 - (1 - u) * (1 - u);
            float k = (1 - u) * (1 - u) * brightness;
            if (k > 0.002f) {
                out.skin(image.x, image.y, image.z, image.age, k, 1.012f + (explosion ? 0.45f : 0.10f) * e,
                        image.seed);
            }
        }
    }

    /**
     * Fills {@code CrystalParameters}: colors A and B with the shader clock and the Glow setting, then the camera's
     * right, up and back vectors in world space; the right vector's w scales depth differences into window depth.
     */
    public float[] parameters(float[] out, long now, float[] right, float[] up, float[] back) {
        double seconds = (now - START) / 1e9 % 3600;
        int a;
        int b;
        if (colorMode.is("Custom")) {
            a = color.argb();
            b = secondColor.argb();
        } else if (colorMode.is("Chroma")) {
            a = Colors.hsb((float) (0.08 * seconds % 1), 0.6f, 1);
            b = Colors.hsb((float) ((0.08 * seconds + 0.33) % 1), 0.7f, 0.75f);
        } else {
            a = Theme.ACCENT;
            b = Theme.ACCENT_SECONDARY;
        }
        ScreenShader.putColor(out, 0, a);
        out[3] = (float) seconds;
        ScreenShader.putColor(out, 4, b);
        out[7] = glow.floatValue();
        for (int i = 0; i < 3; i++) {
            out[8 + i] = right[i];
            out[12 + i] = up[i];
            out[16 + i] = back[i];
        }
        out[11] = 0.5f;
        out[15] = 0;
        out[19] = 0;
        return out;
    }

    private float popLength() {
        return Math.max(0.1f, popDuration.floatValue());
    }

    private static void shapeQuad(CrystalQuads out, double x, double y, double z, float radius, float spin,
                                  float mix, float scale, float alpha, float seed, float[] right, float[] up) {
        int argb = channel(alpha) << 24 | channel(radius / 4) << 16
                | channel(Math.max(-1, Math.min(1, mix)) * 0.5f + 0.5f) << 8 | channel(scale / 4);
        for (int corner = 0; corner < 4; corner++) {
            float sx = corner == 0 || corner == 3 ? -1 : 1;
            float sy = corner < 2 ? -1 : 1;
            out.vertex((float) x + (right[0] * sx + up[0] * sy) * radius,
                    (float) y + (right[1] * sx + up[1] * sy) * radius,
                    (float) z + (right[2] * sx + up[2] * sy) * radius, argb, sx, sy, spin, seed);
        }
    }

    private static int channel(float value) {
        return Math.round(clamp01(value) * 255);
    }

    /** Overshoots to about 1.1 before settling at 1. */
    static float easeOutBack(float u) {
        float x = clamp01(u) - 1;
        return 1 + 2.70158f * x * x * x + 1.70158f * x * x;
    }

    private static float clamp01(float value) {
        return value < 0 ? 0 : value > 1 ? 1 : value;
    }

    private static double distanceSq(double x, double y, double z, double[] point) {
        double dx = x - point[0];
        double dy = y - point[1];
        double dz = z - point[2];
        return dx * dx + dy * dy + dz * dz;
    }

    /** Tells which vanished crystals only left the loaded area, so they leave without a pop. */
    public interface Removals {
        boolean unloaded(Object entity);
    }

    public interface PopSounds {
        /** Plays the Pop Sound option at a crystal's feet. */
        void play(String sound, double x, double y, double z, float volume, float pitch);
    }

    public interface SkinDraws {
        /**
         * One vanilla-model shell at a crystal's feet, posed at {@code age} ticks: its strength (the shader's k),
         * how far its cubes are inflated, and the crystal's seed.
         */
        void skin(double x, double y, double z, float age, float strength, float inflate, float seed);
    }

    private static final class Tracked {
        final Object entity;
        final long firstSeen;
        final long spawnStart;
        final float seed;
        boolean seen;
        boolean popped;
        long popTime;
        double x;
        double y;
        double z;
        float age;
        double centerY;
        float spin;

        Tracked(Object entity, long now, boolean animate, int id) {
            this.entity = entity;
            firstSeen = now;
            spawnStart = animate ? now : now - SECOND;
            double phase = id * 0.618034 % 1;
            // Below 0.999, so a burst's seed never reads as the ground ring's in the pop shader.
            seed = (float) Math.min(0.998, phase < 0 ? phase + 1 : phase);
        }
    }

    private static final class Pop {
        final double x;
        final double y;
        final double z;
        final long nanos;
        boolean matched;

        Pop(double x, double y, double z, long nanos, boolean matched) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.nanos = nanos;
            this.matched = matched;
        }
    }

    /** A crystal as it was when it popped. */
    private static final class Afterimage {
        final double x;
        final double y;
        final double z;
        final double centerY;
        final long nanos;
        final float spin;
        final float seed;
        final float age;

        Afterimage(Tracked crystal, long nanos) {
            x = crystal.x;
            y = crystal.y;
            z = crystal.z;
            centerY = crystal.centerY;
            this.nanos = nanos;
            spin = crystal.spin;
            seed = crystal.seed;
            age = crystal.age;
        }
    }
}
