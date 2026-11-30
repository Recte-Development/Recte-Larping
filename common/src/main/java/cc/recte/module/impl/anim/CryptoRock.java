package cc.recte.module.impl.anim;

import java.util.ArrayList;
import java.util.List;

/**
 * Crypto Mining's pickaxe and the bursts its strikes knock out of the rock: coin chips that arc out and bounce,
 * and dust. Everything is a pure function of the emote's age in ticks, so it replays the same each loop.
 * Positions are in blocks, in the rock's space.
 */
public final class CryptoRock {
    /** The first strike lands at tick 18 and every 18 ticks after. */
    private static final float CYCLE_TICKS = 18f;
    /** Where the pickaxe hits the rock. */
    public static final float STRIKE_X = -0.3672f;
    public static final float STRIKE_Y = 0.37802f;
    public static final float STRIKE_Z = 0.43596f;
    /** Chips fly out around this horizontal direction, away from the player. */
    private static final float OUT_X = -0.6f;
    private static final float OUT_Z = -0.8f;
    private static final int CHIPS = 8;
    private static final int DUST = 5;
    private static final float CHIP_LIFETIME = 28f;
    private static final float DUST_LIFETIME = 9f;
    private static final float CHIP_SCALE = 0.54f;
    private static final float CHIP_FLOOR = 0.08f;
    private static final float DUST_FLOOR = 0.03f;
    /** Mostly bitcoins: indices into the coin kinds. */
    private static final int[] CHIP_KINDS = {0, 0, 0, 0, 2, 2, 1, 3, 4};
    /** A unit cube's 36 triangle vertices (x, y, z, u, v), all on the dust texel of the rock atlas. */
    public static final float[] DUST_CUBE = cube(0.046875f, 0.03125f);

    private CryptoRock() {
    }

    /** Moves the pickaxe from the model root by the tool channel: x, y and z in pixels, angles in radians. */
    public static void placeTool(PropPose pose, float x, float y, float z, float pitch, float yaw, float roll,
                                 float scale) {
        pose.translate(x / 16f, y / 16f, z / 16f);
        pose.rotateZyx(roll, yaw, pitch);
        pose.scale(scale, scale, scale);
    }

    /** Ticks since the latest strike, or -1 before the first. */
    public static float sinceStrike(float age) {
        int cycle = cycle(age);
        return cycle < 0 ? -1f : age - start(cycle);
    }

    private static float start(int cycle) {
        return CYCLE_TICKS + cycle * CYCLE_TICKS;
    }

    private static int cycle(float age) {
        return age < start(0) ? -1 : (int) Math.floor((age - start(0)) / CYCLE_TICKS);
    }

    /** Chips still flying from this and the previous strikes. */
    public static List<Chip> chips(float age) {
        List<Chip> chips = new ArrayList<Chip>();
        int latest = cycle(age);
        if (latest < 0) {
            return chips;
        }
        int oldest = Math.max(0, latest - (int) Math.ceil(CHIP_LIFETIME / CYCLE_TICKS));
        for (int cycle = oldest; cycle <= latest; cycle++) {
            float flight = age - start(cycle);
            if (flight < CHIP_LIFETIME) {
                for (int chip = 0; chip < CHIPS; chip++) {
                    chips.add(chip(cycle, chip, flight));
                }
            }
        }
        return chips;
    }

    private static Chip chip(int cycle, int index, float flight) {
        float spread = (random(cycle, index, 0) - 0.5f) * 2.5f;
        float speed = 0.045f + 0.075f * random(cycle, index, 1);
        float lift = 0.19f + 0.12f * random(cycle, index, 2);
        float delay = random(cycle, index, 3) * 2f;
        float time = Math.max(0f, flight - delay);
        float[] arc = arc(STRIKE_Y, lift, CHIP_FLOOR, time);
        float cos = (float) Math.cos(spread);
        float sin = (float) Math.sin(spread);
        float dirX = OUT_X * cos - OUT_Z * sin;
        float dirZ = OUT_X * sin + OUT_Z * cos;
        float grow = Math.min(1f, time / 2f);
        float fade = clamp((26f - time - delay) / 5f);
        float spin = 0.55f + 0.6f * random(cycle, index, 4);
        int kind = CHIP_KINDS[(int) (random(cycle, index, 5) * CHIP_KINDS.length) % CHIP_KINDS.length];
        return new Chip(kind,
                STRIKE_X + dirX * speed * arc[1], arc[0], STRIKE_Z + dirZ * speed * arc[1],
                time * spin + random(cycle, index, 6) * 6.28f,
                time * spin * 0.6f + random(cycle, index, 7) * 6.28f,
                CHIP_SCALE * (0.4f + 0.6f * grow) * fade);
    }

    /** The latest strike's dust, for 9 ticks. */
    public static List<Dust> dust(float age) {
        List<Dust> dust = new ArrayList<Dust>();
        int cycle = cycle(age);
        if (cycle < 0) {
            return dust;
        }
        float time = age - start(cycle);
        if (time >= DUST_LIFETIME) {
            return dust;
        }
        for (int index = 0; index < DUST; index++) {
            int seed = index + 40;
            float spread = (random(cycle, seed, 0) - 0.5f) * 2.2f;
            float speed = 0.06f + 0.08f * random(cycle, seed, 1);
            float lift = 0.1f + 0.1f * random(cycle, seed, 2);
            float[] arc = arc(STRIKE_Y, lift, DUST_FLOOR, time);
            float cos = (float) Math.cos(spread);
            float sin = (float) Math.sin(spread);
            float dirX = OUT_X * cos - OUT_Z * sin;
            float dirZ = OUT_X * sin + OUT_Z * cos;
            dust.add(new Dust(STRIKE_X + dirX * speed * arc[1], arc[0], STRIKE_Z + dirZ * speed * arc[1],
                    time * (0.7f + random(cycle, seed, 3)),
                    (0.05f + 0.05f * random(cycle, seed, 4)) * clamp((DUST_LIFETIME - time) / 3f)));
        }
        return dust;
    }

    /**
     * Height and horizontal travel time after {@code time} ticks of a throw from {@code height} with upward speed
     * {@code lift} under gravity 0.03; after landing on the floor it bounces once at 42% speed while drifting on
     * at 40% speed.
     */
    private static float[] arc(float height, float lift, float floor, float time) {
        float landing = (lift + (float) Math.sqrt(lift * lift + 0.06f * Math.max(0f, height - floor))) / 0.03f;
        if (time <= landing) {
            return new float[]{height + lift * time - 0.015f * time * time, time};
        }
        float bounceTime = time - landing;
        float bounce = (0.03f * landing - lift) * 0.42f;
        return new float[]{floor + Math.max(0f, bounce * bounceTime - 0.015f * bounceTime * bounceTime),
                landing + bounceTime * 0.4f};
    }

    /** A stable hash of the strike, the particle and the value slot, in [0, 1). */
    static float random(int cycle, int index, int slot) {
        int hash = cycle * 73856093 ^ index * 19349663 ^ slot * 83492791;
        hash = (hash ^ hash >>> 13) * 1274126177;
        hash ^= hash >>> 16;
        return (hash & 0xFFFF) / 65536f;
    }

    private static float clamp(float value) {
        return Math.max(0f, Math.min(1f, value));
    }

    private static float[] cube(float u, float v) {
        float[][] corners = {
                {-0.5f, -0.5f, -0.5f}, {0.5f, -0.5f, -0.5f}, {0.5f, 0.5f, -0.5f}, {-0.5f, 0.5f, -0.5f},
                {-0.5f, -0.5f, 0.5f}, {0.5f, -0.5f, 0.5f}, {0.5f, 0.5f, 0.5f}, {-0.5f, 0.5f, 0.5f}};
        int[][] faces = {{0, 3, 2, 1}, {4, 5, 6, 7}, {0, 1, 5, 4}, {3, 7, 6, 2}, {0, 4, 7, 3}, {1, 2, 6, 5}};
        float[] vertices = new float[faces.length * 6 * 5];
        int at = 0;
        for (int[] face : faces) {
            for (int corner : new int[]{face[0], face[1], face[2], face[0], face[2], face[3]}) {
                vertices[at++] = corners[corner][0];
                vertices[at++] = corners[corner][1];
                vertices[at++] = corners[corner][2];
                vertices[at++] = u;
                vertices[at++] = v;
            }
        }
        return vertices;
    }

    /** A coin chip: which coin, where, its spin angles in radians and its size. */
    public static final class Chip {
        public final int kind;
        public final float x;
        public final float y;
        public final float z;
        public final float yaw;
        public final float pitch;
        public final float scale;

        Chip(int kind, float x, float y, float z, float yaw, float pitch, float scale) {
            this.kind = kind;
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
            this.pitch = pitch;
            this.scale = scale;
        }
    }

    /** A dust cube: where, its spin in radians and its size in blocks. */
    public static final class Dust {
        public final float x;
        public final float y;
        public final float z;
        public final float spin;
        public final float scale;

        Dust(float x, float y, float z, float spin, float scale) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.spin = spin;
            this.scale = scale;
        }
    }
}
