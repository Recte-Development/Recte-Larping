package cc.recte.module.impl.cosmetic;

import cc.recte.module.impl.effect.Sprite;

import java.util.ArrayDeque;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * The Crypto Pets ring: up to {@link #MAX_COINS} coins on a level circle just below the local player's eyes. It
 * turns, the coins bob and spin and take an extra turn when you swing, each casts a soft ring of shadow on the
 * ground below it and sheds sparks that hang where they were dropped. Advance it once per rendered frame, then emit
 * what that frame holds. Times are seconds of game time; positions are world coordinates.
 */
public final class CoinRing {
    public static final int MAX_COINS = 12;
    static final int MAX_SPARKS = 96;
    private static final long SEED = 1129470288L;
    private static final double TWO_PI = Math.PI * 2;
    /** Every coin draws the mesh at this scale before the Size setting. */
    private static final float COIN_SCALE = 0.6f;
    /** The mesh radius; a coin pulled out of a wall keeps this far, times its scale, from the surface. */
    private static final double MESH_RADIUS = 0.3;
    private static final double SHADOW_REACH = 4.5;
    private static final float[] SHADOW_WEIGHTS = {0, 0.22f, 1, 0.22f, 0};
    private static final int SHADOW_SEGMENTS = 64;
    private static final float SPARK_ALPHA = 0.5f;

    private final double[] offset = new double[MAX_COINS];
    private final double[] visibility = new double[MAX_COINS];
    private final Coin[] coins = new Coin[MAX_COINS];
    private final ArrayDeque<Spark> sparks = new ArrayDeque<Spark>();
    private final Random random = new Random(SEED);
    private final double[] hit = new double[3];
    private Object level;
    private double orbit;
    private double swingTurn = 1;
    private double time;
    private double lastSeconds = Double.NaN;
    private boolean wasSwinging;
    private int lastSwingProgress;
    private boolean initialized;
    private int coinCount;
    private boolean sparkTrail;

    public CoinRing() {
        for (int i = 0; i < MAX_COINS; i++) {
            coins[i] = new Coin();
        }
    }

    /** The blocks around the ring, for keeping coins out of walls and finding the ground under them. */
    public interface Blocks {
        /**
         * Whether the segment meets a block's collision shape, or with liquids also a liquid surface, writing the
         * first point it meets into hit as x, y, z.
         */
        boolean clip(double fromX, double fromY, double fromZ, double toX, double toY, double toZ, boolean liquids,
                double[] hit);
    }

    /** Starts over: coins appear at once at their places on the next frame. */
    public void reset() {
        level = null;
        orbit = 0;
        swingTurn = 1;
        time = 0;
        lastSeconds = Double.NaN;
        wasSwinging = false;
        lastSwingProgress = 0;
        initialized = false;
        coinCount = 0;
        sparks.clear();
        random.setSeed(SEED);
        for (int i = 0; i < MAX_COINS; i++) {
            offset[i] = 0;
            visibility[i] = 0;
        }
    }

    /**
     * Advances the ring to this frame. Coins of the included kinds fill the count's slots in turn; with none included
     * nothing shows. Returns whether the frame has anything to draw, which it does not in first person unless
     * {@code inFirstPerson}.
     *
     * @param level any object that changes when the world does, to start over in a new one
     * @param swingProgress the swing counter, which restarts whenever a new swing begins
     */
    public boolean update(double seconds, Object level, double eyeX, double eyeY, double eyeZ, boolean swinging,
            int swingProgress, boolean firstPerson, Blocks blocks, int count, double size, double radius,
            double orbitSpeed, boolean sparkTrail, boolean inFirstPerson, List<CryptoCoin> included) {
        if (level != this.level) {
            reset();
            this.level = level;
        }
        double dt = Double.isNaN(lastSeconds) ? 0 : Math.max(0, Math.min(0.1, seconds - lastSeconds));
        lastSeconds = seconds;
        time += dt;
        int shown = included.isEmpty() ? 0 : count;
        double k = initialized ? 1 - Math.exp(-6 * dt) : 1;
        for (int i = 0; i < MAX_COINS; i++) {
            if (i < shown) {
                offset[i] += (TWO_PI * i / shown - offset[i]) * k;
            }
            visibility[i] += ((i < shown ? 1 : 0) - visibility[i]) * k;
        }
        initialized = true;
        orbit = (orbit + dt * orbitSpeed * 0.9) % TWO_PI;
        if (swinging && (!wasSwinging || swingProgress < lastSwingProgress)) {
            swingTurn = 0;
        }
        wasSwinging = swinging;
        lastSwingProgress = swingProgress;
        swingTurn = Math.min(1, swingTurn + dt / 0.65);
        for (Iterator<Spark> it = sparks.iterator(); it.hasNext(); ) {
            Spark spark = it.next();
            if (time - spark.birth > spark.lifetime) {
                it.remove();
            }
        }
        if (!sparkTrail) {
            sparks.clear();
        }
        this.sparkTrail = sparkTrail;
        coinCount = 0;
        if (firstPerson && !inFirstPerson || included.isEmpty()) {
            return false;
        }
        double turn = swingTurn < 1 ? (1 - Math.pow(1 - swingTurn, 3)) * TWO_PI : 0;
        for (int i = 0; i < MAX_COINS; i++) {
            if (visibility[i] < 0.01) {
                continue;
            }
            Coin coin = coins[coinCount++];
            coin.kind = included.get(i % included.size());
            double scale = size * COIN_SCALE * visibility[i];
            coin.scale = (float) scale;
            double angle = orbit + offset[i];
            double x = eyeX + Math.cos(angle) * radius;
            double y = eyeY - 0.35 + 0.06 * Math.sin(time * 2.1 + i * 1.7);
            double z = eyeZ + Math.sin(angle) * radius;
            if (blocks.clip(eyeX, eyeY, eyeZ, x, y, z, false, hit)) {
                double dx = x - eyeX;
                double dy = y - eyeY;
                double dz = z - eyeZ;
                double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
                double back = MESH_RADIUS * scale / length;
                x = hit[0] - dx * back;
                y = hit[1] - dy * back;
                z = hit[2] - dz * back;
            }
            coin.x = x;
            coin.y = y;
            coin.z = z;
            coin.spin = (float) ((time * 1.6 + i * 0.9 + turn) % TWO_PI);
            coin.shadowAlpha = 0;
            if (blocks.clip(x, y, z, x, y - SHADOW_REACH, z, true, hit)) {
                coin.shadowY = hit[1] + 0.012;
                double fall = Math.max(0, 1 - (y - coin.shadowY) / SHADOW_REACH);
                coin.shadowAlpha = (float) (fall * fall * 0.4 * visibility[i]);
            }
            if (sparkTrail && dt > 0 && random.nextDouble() < dt * 15) {
                Spark spark = new Spark();
                spark.x = x + random.nextGaussian() * 0.06 * scale;
                spark.y = y + random.nextGaussian() * 0.06 * scale;
                spark.z = z + random.nextGaussian() * 0.06 * scale;
                spark.birth = time;
                spark.lifetime = 0.8 + random.nextDouble() * 0.8;
                spark.size = (float) (0.8 + random.nextDouble() * 0.8);
                spark.color = coin.kind.sparkColor;
                sparks.addLast(spark);
                while (sparks.size() > MAX_SPARKS) {
                    sparks.removeFirst();
                }
            }
        }
        return coinCount > 0;
    }

    /** Whether this frame has a coin of the kind, so its texture is worth binding. */
    public boolean shows(CryptoCoin kind) {
        for (int i = 0; i < coinCount; i++) {
            if (coins[i].kind == kind) {
                return true;
            }
        }
        return false;
    }

    /** This frame's coins of one kind, relative to the camera; triangles repeat their last corner. */
    public void emitCoins(CryptoCoin kind, PetMesh mesh, QuadSink sink, double cameraX, double cameraY,
            double cameraZ) {
        for (int i = 0; i < coinCount; i++) {
            Coin coin = coins[i];
            if (coin.kind != kind) {
                continue;
            }
            Affine transform = new Affine()
                    .translate((float) (coin.x - cameraX), (float) (coin.y - cameraY), (float) (coin.z - cameraZ))
                    .rotateY(coin.spin)
                    .scale(coin.scale);
            mesh.emit(sink, transform);
        }
    }

    /** A soft ring of shadow on the ground under each coin, fading as the coin rises; untextured. */
    public void emitShadows(QuadSink sink, double cameraX, double cameraY, double cameraZ) {
        for (int i = 0; i < coinCount; i++) {
            Coin coin = coins[i];
            if (coin.shadowAlpha <= 0) {
                continue;
            }
            float centerX = (float) (coin.x - cameraX);
            float y = (float) (coin.shadowY - cameraY);
            float centerZ = (float) (coin.z - cameraZ);
            float ringRadius = 0.18f * coin.scale;
            float width = 0.16f * coin.scale;
            float[] edges = {ringRadius - width, ringRadius - width / 2, ringRadius, ringRadius + width / 2,
                    ringRadius + width};
            int color = Argb.withAlpha(0, (int) (Math.min(1f, coin.shadowAlpha) * 255));
            for (int band = 0; band < 4; band++) {
                float inner = Math.max(0, edges[band]);
                float outer = Math.max(0, edges[band + 1]);
                int innerColor = Argb.scaleAlpha(color, SHADOW_WEIGHTS[band]);
                int outerColor = Argb.scaleAlpha(color, SHADOW_WEIGHTS[band + 1]);
                for (int j = 0; j < SHADOW_SEGMENTS; j++) {
                    double from = j * Math.PI / 32;
                    double to = (j + 1) * Math.PI / 32;
                    float cosFrom = (float) Math.cos(from);
                    float sinFrom = (float) Math.sin(from);
                    float cosTo = (float) Math.cos(to);
                    float sinTo = (float) Math.sin(to);
                    sink.vertex(centerX + cosFrom * inner, y, centerZ + sinFrom * inner, 0, 0, innerColor);
                    sink.vertex(centerX + cosTo * inner, y, centerZ + sinTo * inner, 0, 0, innerColor);
                    sink.vertex(centerX + cosTo * outer, y, centerZ + sinTo * outer, 0, 0, outerColor);
                    sink.vertex(centerX + cosFrom * outer, y, centerZ + sinFrom * outer, 0, 0, outerColor);
                }
            }
        }
    }

    /** Whether this frame has sparks to draw. */
    public boolean hasSparks() {
        return coinCount > 0 && sparkTrail && !sparks.isEmpty();
    }

    /**
     * The sparks as star sprites from the effects atlas, facing the camera along its right and up axes, rising and
     * fading over their life, oldest first. A glow pass draws them again with {@code spread} &gt; 1 and a lower
     * {@code opacity}.
     */
    public void emitSparks(QuadSink sink, double cameraX, double cameraY, double cameraZ, float[] right, float[] up,
            double size, float spread, float opacity) {
        float angle = (float) time;
        float cos = (float) Math.cos(angle);
        float sin = (float) Math.sin(angle);
        for (Spark spark : sparks) {
            float fade = (float) Math.max(0, Math.min(1, 1 - (time - spark.birth) / spark.lifetime));
            float half = (float) (0.035 * size * fade * spark.size) * spread;
            if (half <= 0) {
                continue;
            }
            int color = Argb.withAlpha(spark.color, (int) (fade * fade * SPARK_ALPHA * opacity * 255));
            float x = (float) (spark.x - cameraX);
            float y = (float) (spark.y + 0.08 * (1 - fade) - cameraY);
            float z = (float) (spark.z - cameraZ);
            for (int corner = 0; corner < 4; corner++) {
                int sx = corner == 1 || corner == 2 ? 1 : -1;
                int sy = corner < 2 ? -1 : 1;
                float a = (sx * cos - sy * sin) * half;
                float b = (sx * sin + sy * cos) * half;
                sink.vertex(x + right[0] * a + up[0] * b, y + right[1] * a + up[1] * b, z + right[2] * a + up[2] * b,
                        sx < 0 ? Sprite.STAR.u0 : Sprite.STAR.u1, sy < 0 ? Sprite.STAR.v1 : Sprite.STAR.v0, color);
            }
        }
    }

    int sparkCount() {
        return sparks.size();
    }

    Coin coin(int index) {
        return coins[index];
    }

    int coinCount() {
        return coinCount;
    }

    static final class Coin {
        CryptoCoin kind;
        double x;
        double y;
        double z;
        float spin;
        float scale;
        double shadowY;
        float shadowAlpha;
    }

    private static final class Spark {
        double x;
        double y;
        double z;
        double birth;
        double lifetime;
        float size;
        int color;
    }
}
