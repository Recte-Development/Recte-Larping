package cc.recte.module.impl.effect;

import java.util.Arrays;
import java.util.Comparator;
import java.util.Random;

/**
 * HitFX's burst field, in the reference client's motion model: particles start in a shape around the burst point,
 * fly with damping, gravity and a little wobble, and bouncing ones hit blocks and settle on floors; rings stay put
 * and grow. Ticked at 20 Hz, drawn from the effect atlas.
 */
public final class HitParticles {
    /** The reference's hard limit. */
    public static final int CAPACITY = 2048;
    private static final double TICK = 0.05;
    /** The bloom stand-in: a halo this many times the particle's size, at this fraction of its opacity. */
    private static final float HALO_SIZE = 2.4f;
    private static final float HALO_ALPHA = 0.3f;

    public enum Style {
        SPARK, GLOW, CIRCLE, STAR, TEXTURED, STREAK, RING, TRIANGLE, CRYSTAL, PETAL, BILL
    }

    /** Where particles start, relative to the burst point and scaled by the burst's spread. */
    public enum Shape {
        /** All at the point. */
        POINT,
        /** Anywhere in a unit box. */
        BOX,
        /** Anywhere in a ball of radius one half. */
        BALL
    }

    /** Which sprite sheet the flat styles take their shapes from. */
    public enum Sheet {
        EFFECTS(new Sprite[] {Sprite.GLOW, Sprite.DISC, Sprite.SPARK, Sprite.STAR, Sprite.DIAMOND, Sprite.SHARD,
                Sprite.PETAL, Sprite.SMOKE, Sprite.STREAK}),
        ENERGY(new Sprite[] {Sprite.FLARE_GLOW, Sprite.FLARE_RING, Sprite.FLARE_SPARK, Sprite.FLARE_STAR,
                Sprite.FLARE_BURST, Sprite.FLARE_SLASH, Sprite.FLARE_CRESCENT, Sprite.FLARE_SMOKE, Sprite.FLARE_STREAK}),
        /** One soft glow for every style. */
        BLOOM(new Sprite[] {Sprite.BLOOM, Sprite.BLOOM, Sprite.BLOOM, Sprite.BLOOM, Sprite.BLOOM, Sprite.BLOOM,
                Sprite.BLOOM, Sprite.BLOOM, Sprite.BLOOM});

        private final Sprite[] cells;

        Sheet(Sprite[] cells) {
            this.cells = cells;
        }

        Sprite sprite(Style style) {
            switch (style) {
                case GLOW:
                    return cells[0];
                case CIRCLE:
                    return cells[1];
                case SPARK:
                    return cells[2];
                case STAR:
                    return cells[3];
                case TRIANGLE:
                    return cells[4];
                case TEXTURED:
                case CRYSTAL:
                    return cells[5];
                case PETAL:
                    return cells[6];
                default:
                    return cells[8];
            }
        }
    }

    /** What one call to {@link #spawn} emits. Callers reuse one and set every field a burst depends on. */
    public static final class Burst {
        public Style style = Style.GLOW;
        public Shape shape = Shape.POINT;
        public Sheet sheet = Sheet.EFFECTS;
        public boolean additive = true;
        public AlphaCurve fade = AlphaCurve.SMOOTH;
        public SizeCurve sizeCurve = SizeCurve.POP;
        public int count = 8;
        public int color = 0xFFFFFFFF;
        public int endColor = 0xFFFFFFFF;
        /** Life in seconds, picked between these. */
        public double minLife = 0.3, maxLife = 0.65;
        /** Half size in blocks, picked between these. */
        public double minSize = 0.04, maxSize = 0.1;
        /** How far the start shape reaches along each axis. */
        public double spreadX = 1, spreadY = 1, spreadZ = 1;
        /** Start speed in blocks per second, before {@link #horizontal} and the biases. */
        public double speed = 0.7;
        /** Scales the horizontal start speed. */
        public double horizontal = 1;
        /** Added to the start velocity. */
        public double biasX, biasY = 0.3, biasZ;
        /** Seconds before the particle appears and starts moving. */
        public double delay;
        /** Downward acceleration, blocks per second squared. */
        public double gravity = 0.4;
        /** Velocity lost per second: it keeps exp(-rate) of itself each second. */
        public double dampingRate = 1.2;
        /** Amplitude of a sideways and vertical wobble, blocks per second. */
        public double wobble = 0.2;
        /** Spin in radians per second, picked between these; NaN min means minus {@link #maxSpin}. */
        public double minSpin = Double.NaN, maxSpin = 3;
        /** Only damping and gravity: no wobble, and the start velocity may point down as far as up. */
        public boolean simple;
        /** Cycles each particle through the hues instead of its colors. */
        public boolean rainbow;
        /** The fade curve is raised to this power. */
        public double fadePower = 1;
        /** Adds a soft halo, standing in for the reference's shared glow pass. */
        public boolean glow = true;
        /** Rings: the radius they grow to, and their width. */
        public double ringRadius = 1, ringWidth = 0.035;
        /** Bouncing particles never start below this height (NaN for no floor). */
        public double floorY = Double.NaN;
        /** Rings lie across this direction. */
        public double normalX, normalY = 1, normalZ;
        /** Particles farther than this from the camera are not drawn. */
        public double viewDistance = 64;
        /** No more particles than this in the field. */
        public int maximum = CAPACITY;
        /** Particles hit blocks, bounce, and settle on floors once slow. */
        public boolean bounces;
    }

    private final Particle[] particles = new Particle[CAPACITY];
    private final Particle[] visible = new Particle[CAPACITY];
    private final Random random;
    private final double[] hit = new double[6];
    private final double[] scratch = new double[60];
    private int count;
    private double cameraX, cameraY, cameraZ;

    private final Comparator<Particle> farToNear = new Comparator<Particle>() {
        @Override
        public int compare(Particle a, Particle b) {
            return Double.compare(b.distanceSq, a.distanceSq);
        }
    };

    public HitParticles(Random random) {
        this.random = random;
        for (int i = 0; i < CAPACITY; i++) {
            particles[i] = new Particle();
        }
    }

    public int size() {
        return count;
    }

    public void clear() {
        count = 0;
    }

    private double between(double min, double max) {
        return min + random.nextDouble() * (max - min);
    }

    public void spawn(double x, double y, double z, Burst burst) {
        int limit = Math.min(Math.max(burst.maximum, 0), CAPACITY);
        for (int i = 0; i < burst.count && count < limit; i++) {
            Particle p = particles[count++];
            p.index = count;
            double angle = between(0, Math.PI * 2);
            double dx = 0;
            double dy = 0;
            double dz = 0;
            if (burst.shape == Shape.BOX) {
                dy = between(-0.5, 0.5);
                dx = between(-0.5, 0.5);
                dz = between(-0.5, 0.5);
            } else if (burst.shape == Shape.BALL) {
                double up = between(-1, 1);
                double reach = Math.cbrt(random.nextDouble()) * 0.5;
                double across = Math.sqrt(1 - up * up) * reach;
                dx = Math.cos(angle) * across;
                dz = Math.sin(angle) * across;
                dy = up * reach;
            }
            p.x = p.prevX = x + dx * burst.spreadX;
            p.y = p.prevY = y + dy * burst.spreadY;
            p.z = p.prevZ = z + dz * burst.spreadZ;
            p.vx = between(-1, 1) * burst.speed * burst.horizontal + burst.biasX;
            p.vz = between(-1, 1) * burst.speed * burst.horizontal + burst.biasZ;
            p.vy = between(burst.simple ? -1 : -0.4, 1) * burst.speed + burst.biasY;
            p.age = -Math.max(0, burst.delay);
            p.life = Math.max(0.05, between(burst.minLife, burst.maxLife));
            p.size = Math.max(0.001, between(burst.minSize, burst.maxSize));
            if (burst.bounces && !Double.isNaN(burst.floorY)) {
                p.y = p.prevY = Math.max(p.y, burst.floorY + p.size * 1.2 + 0.002);
            }
            p.yaw = angle;
            p.yawSpeed = between(Double.isNaN(burst.minSpin) ? -burst.maxSpin : burst.minSpin, burst.maxSpin);
            p.spin = between(0, Math.PI * 2);
            p.simple = burst.simple;
            p.rainbow = burst.rainbow;
            p.fadePower = burst.fadePower;
            p.gravity = burst.gravity;
            p.damping = Math.exp(-Math.max(0, burst.dampingRate) * TICK);
            p.wobble = burst.wobble;
            p.fade = burst.fade;
            p.sizeCurve = burst.sizeCurve;
            p.additive = burst.additive;
            p.color = burst.style == Style.BILL ? burst.color
                    : Colors.lerp(burst.color, burst.endColor, (float) (random.nextDouble() * 0.35));
            p.endColor = burst.endColor;
            p.glow = burst.glow;
            p.style = burst.style;
            p.sheet = burst.sheet;
            p.bounces = burst.bounces;
            p.landed = false;
            p.normalX = burst.normalX;
            p.normalY = burst.normalY;
            p.normalZ = burst.normalZ;
            p.pitch = p.bank = p.pitchSpeed = p.bankSpeed = 0;
            if (burst.style == Style.BILL || burst.style == Style.CRYSTAL) {
                p.pitch = between(0, Math.PI * 2);
                p.bank = between(0, Math.PI * 2);
                p.pitchSpeed = between(-2.4, 2.4);
                p.bankSpeed = between(-1.8, 1.8);
            }
            p.ringRadius = burst.ringRadius;
            p.ringWidth = burst.ringWidth;
            p.viewDistance = Math.max(0, burst.viewDistance);
        }
    }

    /** One 20 Hz step; bouncing particles trace their move against the world's blocks. */
    public void tick(EffectWorld world) {
        int i = 0;
        while (i < count) {
            Particle p = particles[i];
            p.age += TICK;
            if (p.age >= p.life) {
                particles[i] = particles[--count];
                particles[count] = p;
                continue;
            }
            p.prevX = p.x;
            p.prevY = p.y;
            p.prevZ = p.z;
            if (p.age >= 0 && p.style != Style.RING && !p.landed) {
                if (p.simple) {
                    p.x += p.vx * TICK;
                    p.y += p.vy * TICK;
                    p.z += p.vz * TICK;
                    p.vx *= p.damping;
                    p.vz *= p.damping;
                    p.vy = (p.vy - p.gravity * TICK) * p.damping;
                } else {
                    double phase = p.spin + p.age * 3;
                    p.vx *= p.damping;
                    p.vz *= p.damping;
                    p.vy = (p.vy - p.gravity * TICK) * p.damping;
                    p.x += (p.vx + Math.sin(phase) * p.wobble) * TICK;
                    p.y += (p.vy + Math.cos(phase * 1.3) * p.wobble * 0.4) * TICK;
                    p.z += (p.vz + Math.cos(phase * 0.83) * p.wobble) * TICK;
                    if (p.bounces) {
                        collide(p, world);
                    }
                }
            }
            i++;
        }
    }

    /**
     * Traces the step just taken, a little below the particle's center; on a hit the particle sits on the surface,
     * then settles if it struck a floor slowly enough, or bounces off it.
     */
    private void collide(Particle p, EffectWorld world) {
        double dx = p.x - p.prevX;
        double dy = p.y - p.prevY;
        double dz = p.z - p.prevZ;
        if (dx * dx + dy * dy + dz * dz < 1e-12) {
            return;
        }
        double below = p.style == Style.CRYSTAL ? p.size * 1.2 : 0.015;
        if (!world.raycast(p.prevX, p.prevY - below, p.prevZ, p.x, p.y - below, p.z, hit)) {
            return;
        }
        double nx = hit[3];
        double ny = hit[4];
        double nz = hit[5];
        p.x = hit[0] + nx * 0.002;
        p.y = hit[1] + below + ny * 0.002;
        p.z = hit[2] + nz * 0.002;
        double into = p.vx * nx + p.vy * ny + p.vz * nz;
        if (into >= 0) {
            return;
        }
        if (ny > 0.5 && -into < 0.55) {
            p.landed = true;
            p.vx = p.vy = p.vz = 0;
            p.yaw += p.age * p.yawSpeed;
            p.pitch += p.age * p.pitchSpeed;
            p.bank += p.age * p.bankSpeed;
            p.yawSpeed = p.pitchSpeed = p.bankSpeed = 0;
            if (p.style == Style.CRYSTAL) {
                p.y = hit[1] + Crystal.lowest(p.size, p.pitch, p.bank) + 0.002;
            }
        } else {
            double kick = 1.38 * into;
            p.vx = (p.vx - kick * nx) * 0.72;
            p.vy = (p.vy - kick * ny) * 0.72;
            p.vz = (p.vz - kick * nz) * 0.72;
        }
    }

    public void render(EffectFrame frame, Mesh mesh) {
        cameraX = frame.cameraX;
        cameraY = frame.cameraY;
        cameraZ = frame.cameraZ;
        float partial = Easing.clamp01(frame.partialTicks);
        int shown = 0;
        boolean blended = false;
        for (int i = 0; i < count; i++) {
            Particle p = particles[i];
            double age = p.age + partial * TICK;
            if (age < 0) {
                continue;
            }
            p.drawX = p.prevX + (p.x - p.prevX) * partial;
            p.drawY = p.prevY + (p.y - p.prevY) * partial;
            p.drawZ = p.prevZ + (p.z - p.prevZ) * partial;
            p.distanceSq = frame.distanceSq(p.drawX, p.drawY, p.drawZ);
            if (p.distanceSq > p.viewDistance * p.viewDistance) {
                continue;
            }
            float t = Easing.clamp01((float) (age / p.life));
            int rgb = p.rainbow ? rainbow(frame.time, p.index) : Colors.lerp(p.color, p.endColor, t);
            float alpha = p.fade.at(t);
            if (p.fadePower != 1) {
                alpha = (float) Math.pow(alpha, p.fadePower);
            }
            p.drawColor = Colors.scaleAlpha(rgb, alpha);
            if ((p.drawColor >>> 24) == 0) {
                continue;
            }
            p.drawAge = age;
            p.drawT = t;
            visible[shown++] = p;
            blended |= !p.additive;
        }
        if (blended) {
            Arrays.sort(visible, 0, shown, farToNear);
        }
        for (int i = 0; i < shown; i++) {
            draw(mesh, visible[i]);
            visible[i] = null;
        }
    }

    private static int rainbow(double time, int index) {
        long hue = ((long) (time * 1000) / 12 + index * 14L) % 360;
        return Colors.hsb(hue / 360f, 0.7f, 1f);
    }

    private void draw(Mesh mesh, Particle p) {
        Mesh.Layer layer = p.additive ? Mesh.Layer.ADDITIVE : Mesh.Layer.ALPHA;
        double age = p.drawAge;
        int color = p.drawColor;
        if (p.style == Style.RING) {
            float radius = (float) (p.ringRadius * (1 - Math.pow(1 - p.drawT, 3)));
            ring(mesh, layer, p.drawX, p.drawY, p.drawZ, radius, (float) p.ringWidth, color, p.normalX, p.normalY,
                    p.normalZ);
            if (p.glow) {
                ring(mesh, Mesh.Layer.ADDITIVE, p.drawX, p.drawY, p.drawZ, radius, (float) p.ringWidth * HALO_SIZE,
                        Colors.scaleAlpha(color, HALO_ALPHA), p.normalX, p.normalY, p.normalZ);
            }
            return;
        }
        float size = (float) (p.size * p.sizeCurve.at(p.drawT));
        double yaw = p.yaw + age * p.yawSpeed;
        double pitch = p.pitch + age * p.pitchSpeed;
        double bank = p.bank + age * p.bankSpeed;
        if (p.style == Style.BILL) {
            Bill.draw(mesh, layer, scratch, p.drawX, p.drawY, p.drawZ, size, yaw, pitch, bank, p.spin + age * 4, color);
        } else if (p.style == Style.CRYSTAL) {
            Crystal.draw(mesh, layer, scratch, p.drawX, p.drawY, p.drawZ, size, yaw, pitch, bank, color);
        } else {
            float rotation = (float) yaw;
            float stretch = 1f;
            if (p.style == Style.STREAK || p.style == Style.SPARK) {
                rotation = mesh.screenAngle((float) p.vx, (float) p.vy, (float) p.vz);
                stretch = p.style == Style.STREAK ? 3f : 1.6f;
            }
            mesh.sprite(layer, p.sheet.sprite(p.style), p.drawX, p.drawY, p.drawZ, size, rotation, stretch, color);
            if (p.glow) {
                mesh.sprite(Mesh.Layer.ADDITIVE, Sprite.BLOOM, p.drawX, p.drawY, p.drawZ, size * HALO_SIZE, 0f,
                        Colors.scaleAlpha(color, HALO_ALPHA));
            }
        }
    }

    /**
     * A soft ring across a normal: four bands whose opacity rises from nothing to full at the radius and falls back,
     * passing 0.22 a quarter-width inside and outside it.
     */
    static void ring(Mesh mesh, Mesh.Layer layer, double x, double y, double z, float radius, float width, int argb,
                     double nx, double ny, double nz) {
        double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (length < 1e-8) {
            nx = 0;
            ny = 1;
            nz = 0;
        } else {
            nx /= length;
            ny /= length;
            nz /= length;
        }
        double ax = Math.abs(ny) > 0.95 ? 1 : -nz;
        double ay = 0;
        double az = Math.abs(ny) > 0.95 ? 0 : nx;
        double along = ax * nx + ay * ny + az * nz;
        ax -= nx * along;
        ay -= ny * along;
        az -= nz * along;
        double norm = Math.sqrt(ax * ax + ay * ay + az * az);
        ax /= norm;
        ay /= norm;
        az /= norm;
        double bx = ay * nz - az * ny;
        double by = az * nx - ax * nz;
        double bz = ax * ny - ay * nx;
        for (int band = 0; band < 4; band++) {
            double inner = Math.max(0, radius + (band / 2.0 - 1) * width);
            double outer = Math.max(0, radius + ((band + 1) / 2.0 - 1) * width);
            float innerAlpha = band == 0 ? 0f : band == 2 ? 1f : 0.22f;
            float outerAlpha = band == 3 ? 0f : band == 1 ? 1f : 0.22f;
            int innerColor = Colors.scaleAlpha(argb, innerAlpha);
            int outerColor = Colors.scaleAlpha(argb, outerAlpha);
            for (int i = 0; i < 64; i++) {
                double a0 = Math.PI * 2 * i / 64;
                double a1 = Math.PI * 2 * (i + 1) / 64;
                double c0 = Math.cos(a0);
                double s0 = Math.sin(a0);
                double c1 = Math.cos(a1);
                double s1 = Math.sin(a1);
                double x0 = ax * c0 + bx * s0;
                double y0 = ay * c0 + by * s0;
                double z0 = az * c0 + bz * s0;
                double x1 = ax * c1 + bx * s1;
                double y1 = ay * c1 + by * s1;
                double z1 = az * c1 + bz * s1;
                mesh.quad(layer, x + x0 * inner, y + y0 * inner, z + z0 * inner, innerColor,
                        x + x1 * inner, y + y1 * inner, z + z1 * inner, innerColor,
                        x + x1 * outer, y + y1 * outer, z + z1 * outer, outerColor,
                        x + x0 * outer, y + y0 * outer, z + z0 * outer, outerColor);
            }
        }
    }

    private static final class Particle {
        double x, y, z;
        double prevX, prevY, prevZ;
        double vx, vy, vz;
        double age;
        double life;
        double size;
        double yaw, yawSpeed;
        double spin;
        double pitch, bank, pitchSpeed, bankSpeed;
        double gravity;
        double damping;
        double wobble;
        double ringRadius, ringWidth;
        double viewDistance;
        double normalX, normalY, normalZ;
        double fadePower;
        boolean bounces;
        boolean landed;
        boolean simple;
        boolean rainbow;
        boolean additive;
        boolean glow;
        int color, endColor;
        int index;
        Style style;
        Sheet sheet;
        AlphaCurve fade;
        SizeCurve sizeCurve;
        double drawX, drawY, drawZ;
        double drawAge;
        float drawT;
        double distanceSq;
        int drawColor;
    }

    /** The tumbling shard of the Heavy preset: an elongated octahedron, its faces shaded by a fixed light. */
    public static final class Crystal {
        private static final double[] VERTICES = {0, 1.15, 0, 0, -0.8, 0, -0.5, 0, 0, 0, 0, -0.32, 0.6, 0.1, 0, 0, 0, 0.4};
        private static final int[][] FACES = {{0, 3, 2}, {0, 4, 3}, {0, 5, 4}, {0, 2, 5},
                {1, 2, 3}, {1, 3, 4}, {1, 4, 5}, {1, 5, 2}};

        private Crystal() {
        }

        /** How far the crystal reaches below its center when tilted by pitch and bank. */
        static double lowest(double size, double pitch, double bank) {
            double cp = Math.cos(pitch);
            double sp = Math.sin(pitch);
            double cb = Math.cos(bank);
            double sb = Math.sin(bank);
            double low = 0;
            for (int i = 0; i < VERTICES.length; i += 3) {
                low = Math.min(low, (VERTICES[i] * sb + VERTICES[i + 1] * cb) * cp - VERTICES[i + 2] * sp);
            }
            return -low * size;
        }

        /** Vertices of the crystal, scaled and turned by bank (about z), pitch (about x) and yaw (about y). */
        static void place(double[] out, double size, double yaw, double pitch, double bank) {
            double cy = Math.cos(yaw);
            double sy = Math.sin(yaw);
            double cp = Math.cos(pitch);
            double sp = Math.sin(pitch);
            double cb = Math.cos(bank);
            double sb = Math.sin(bank);
            for (int i = 0; i < VERTICES.length; i += 3) {
                double x = VERTICES[i] * cb - VERTICES[i + 1] * sb;
                double y = VERTICES[i] * sb + VERTICES[i + 1] * cb;
                double z = y * sp + VERTICES[i + 2] * cp;
                y = y * cp - VERTICES[i + 2] * sp;
                out[i] = (x * cy + z * sy) * size;
                out[i + 1] = y * size;
                out[i + 2] = (-x * sy + z * cy) * size;
            }
        }

        /** Draws the crystal centered on the point; {@code scratch} holds at least 18 values. */
        public static void draw(Mesh mesh, Mesh.Layer layer, double[] scratch, double x, double y, double z,
                                double size, double yaw, double pitch, double bank, int argb) {
            place(scratch, size, yaw, pitch, bank);
            for (int[] face : FACES) {
                int a = face[0] * 3;
                int b = face[1] * 3;
                int c = face[2] * 3;
                int shaded = shade(scratch, a, b, c, argb);
                mesh.triangle(layer, x + scratch[a], y + scratch[a + 1], z + scratch[a + 2],
                        x + scratch[b], y + scratch[b + 1], z + scratch[b + 2],
                        x + scratch[c], y + scratch[c + 1], z + scratch[c + 2], shaded);
            }
        }

        private static int shade(double[] v, int a, int b, int c, int argb) {
            double ex = v[b] - v[a];
            double ey = v[b + 1] - v[a + 1];
            double ez = v[b + 2] - v[a + 2];
            double fx = v[c] - v[a];
            double fy = v[c + 1] - v[a + 1];
            double fz = v[c + 2] - v[a + 2];
            double nx = ey * fz - ez * fy;
            double ny = ez * fx - ex * fz;
            double nz = ex * fy - ey * fx;
            double length = Math.max(1e-12, Math.sqrt(nx * nx + ny * ny + nz * nz));
            double light = 0.68 + 0.32 * Math.max(0, (nx * 0.3 + ny * 0.8 + nz * 0.52) / length);
            return darken(argb, light);
        }
    }

    /**
     * The Cash preset's bill: a thin slab in five strips with a gentle wave, the front and back of the bill on its
     * faces and plain paper on its edges.
     */
    public static final class Bill {
        static final int STRIPS = 5;
        /** Half height over half length, from the bill art's 512x216 texels. */
        static final double HALF_HEIGHT = 0.421875;
        private static final int[][] FACES = new int[18][];

        static {
            for (int s = 0; s < 4; s++) {
                int a = s * 4;
                int b = a + 4;
                FACES[s * 4] = new int[] {a, b, b + 1, a + 1};
                FACES[s * 4 + 1] = new int[] {a + 3, b + 3, b + 2, a + 2};
                FACES[s * 4 + 2] = new int[] {a + 1, b + 1, b + 3, a + 3};
                FACES[s * 4 + 3] = new int[] {a + 2, b + 2, b, a};
            }
            FACES[16] = new int[] {0, 1, 3, 2};
            FACES[17] = new int[] {18, 19, 17, 16};
        }

        private Bill() {
        }

        static boolean isEdge(int face) {
            return face >= 16 || face % 4 >= 2;
        }

        /** Texture coordinates within cash.png for a face corner: the front on the left, the back mirrored right. */
        static double textureU(int face, int corner) {
            int strip = FACES[face][corner] / 4;
            return face % 4 == 0 ? (8.5 + strip * 511.0 / 4) / 1056 : (536.5 + (4 - strip) * 511.0 / 4) / 1056;
        }

        static double textureV(int face, int corner) {
            return (FACES[face][corner] % 2 == 1 ? 20.5 : 235.5) / 256;
        }

        /** Twenty corners: four per strip across the bill's length, turned by bank, pitch, then yaw. */
        static void place(double[] out, double size, double yaw, double pitch, double bank, double wave) {
            double cy = Math.cos(yaw);
            double sy = Math.sin(yaw);
            double cp = Math.cos(pitch);
            double sp = Math.sin(pitch);
            double cb = Math.cos(bank);
            double sb = Math.sin(bank);
            for (int s = 0; s < STRIPS; s++) {
                double along = (s * 0.5 - 1) * size;
                double bend = Math.sin(s * Math.PI / 4 + wave) * size * 0.1;
                for (int c = 0; c < 4; c++) {
                    double across = (c % 2 == 0 ? -1 : 1) * size * HALF_HEIGHT;
                    double depth = bend + (c < 2 ? 1 : -1) * size * 0.004;
                    double x = cb * along - sb * across;
                    double y = sb * along + cb * across;
                    double z = sp * y + cp * depth;
                    y = cp * y - sp * depth;
                    int i = (s * 4 + c) * 3;
                    out[i] = cy * x + sy * z;
                    out[i + 1] = y;
                    out[i + 2] = -sy * x + cy * z;
                }
            }
        }

        /** Draws the bill centered on the point; {@code scratch} holds at least 60 values. */
        public static void draw(Mesh mesh, Mesh.Layer layer, double[] scratch, double x, double y, double z,
                                double size, double yaw, double pitch, double bank, double wave, int argb) {
            place(scratch, size, yaw, pitch, bank, wave);
            for (int face = 0; face < FACES.length; face++) {
                int[] corners = FACES[face];
                int shaded = shade(scratch, corners, isEdge(face), argb);
                float[] uv = new float[8];
                for (int c = 0; c < 4; c++) {
                    uv[c * 2] = isEdge(face) ? Sprite.WHITE.centerU() : Sprite.CASH.u(textureU(face, c));
                    uv[c * 2 + 1] = isEdge(face) ? Sprite.WHITE.centerV() : Sprite.CASH.v(textureV(face, c));
                }
                int a = corners[0] * 3;
                int b = corners[1] * 3;
                int c = corners[2] * 3;
                int d = corners[3] * 3;
                mesh.texturedQuad(layer, x + scratch[a], y + scratch[a + 1], z + scratch[a + 2], uv[0], uv[1],
                        x + scratch[b], y + scratch[b + 1], z + scratch[b + 2], uv[2], uv[3],
                        x + scratch[c], y + scratch[c + 1], z + scratch[c + 2], uv[4], uv[5],
                        x + scratch[d], y + scratch[d + 1], z + scratch[d + 2], uv[6], uv[7], shaded);
            }
        }

        private static int shade(double[] v, int[] corners, boolean edge, int argb) {
            int a = corners[0] * 3;
            int b = corners[1] * 3;
            int c = corners[2] * 3;
            double ex = v[b] - v[a];
            double ey = v[b + 1] - v[a + 1];
            double ez = v[b + 2] - v[a + 2];
            double fx = v[c] - v[a];
            double fy = v[c + 1] - v[a + 1];
            double fz = v[c + 2] - v[a + 2];
            double nx = ey * fz - ez * fy;
            double ny = ez * fx - ex * fz;
            double nz = ex * fy - ey * fx;
            double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
            double lit = Math.max(0, (-nx * 0.3 + ny * 0.8 + nz * 0.5) / (length * Math.sqrt(0.98)));
            return darken(argb, edge ? 0.6 + 0.2 * lit : 0.72 + 0.28 * lit);
        }
    }

    /** Scales the color channels, keeping alpha. */
    private static int darken(int argb, double light) {
        int r = (int) (((argb >> 16) & 0xFF) * light);
        int g = (int) (((argb >> 8) & 0xFF) * light);
        int b = (int) ((argb & 0xFF) * light);
        return (argb & 0xFF000000) | (r << 16) | (g << 8) | b;
    }
}
