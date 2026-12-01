package cc.recte.module.impl.cosmetic;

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
    private static final long SEED = 1129470288L;
    private static final double TWO_PI = Math.PI * 2;
    /** Every coin draws the mesh at this scale before the Size setting. */
    private static final float COIN_SCALE = 0.6f;
    /** The mesh radius; a coin pulled out of a wall keeps this far, times its scale, from the surface. */
    private static final double MESH_RADIUS = 0.3;
    private static final float SPARK_STRENGTH = 0.5f;

    private final double[] offset = new double[MAX_COINS];
    private final double[] visibility = new double[MAX_COINS];
    private final Coin[] coins = new Coin[MAX_COINS];
    private final SparkTrail sparks = new SparkTrail();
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
            int swingProgress, boolean firstPerson, BlockClip blocks, int count, double size, double radius,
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
        sparks.expire(time);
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
            if (blocks.clip(x, y, z, x, y - GroundShadow.REACH, z, true, hit)) {
                coin.shadowY = hit[1] + 0.012;
                coin.shadowAlpha = GroundShadow.alpha(y - coin.shadowY) * (float) visibility[i];
            }
            if (sparkTrail && dt > 0 && random.nextDouble() < dt * 15) {
                sparks.add(x, y, z, 0.06 * scale, time, coin.kind.sparkColor, random);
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
            if (coin.shadowAlpha > 0) {
                GroundShadow.emit(sink, (float) (coin.x - cameraX), (float) (coin.shadowY - cameraY),
                        (float) (coin.z - cameraZ), 0.18f * coin.scale, 0.16f * coin.scale, coin.shadowAlpha);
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
        sparks.emit(sink, cameraX, cameraY, cameraZ, right, up, time, size, SPARK_STRENGTH, spread, opacity);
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
}
