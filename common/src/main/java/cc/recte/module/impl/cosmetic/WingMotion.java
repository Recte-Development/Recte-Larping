package cc.recte.module.impl.cosmetic;

/**
 * One wearer's wing animation inputs, smoothed once per frame. Time comes from the wearer's own age in ticks, so the
 * motion is frame-rate independent and freezes with the entity.
 */
public final class WingMotion {
    private static final float TWO_PI = (float) (Math.PI * 2);
    // Vanilla eases the elytra toward its target by 0.3 per tick; the same response as a per-second time constant.
    private static final float DIVE_SECONDS = 0.1402f;

    private boolean initialized;
    private boolean reset;
    private float lastAge;
    private double lastX;
    private double lastY;
    private double lastZ;
    private float dtTicks;

    float age;
    float crouch;
    float walk;
    float flight;
    float falling;
    float dive;
    float boost;
    float boostPhase;
    float dragonPhase;
    boolean fallFlying;
    float fallFlyingTicks;
    private long lastSeenTick;

    /**
     * @param walkSpeed vanilla walk animation speed, about 1 at a sprint
     * @param falling airborne without riding, climbing or gliding
     * @param velocityY with speed, the wearer's motion this tick in blocks; a steep descent while gliding is a dive
     */
    public void update(float age, boolean crouching, float walkSpeed, boolean fallFlying, float fallFlyingTicks,
                       boolean falling, double x, double y, double z, double velocityY, double speed,
                       boolean boosted) {
        float walkTarget = clamp01(walkSpeed);
        double dx = x - lastX;
        double dy = y - lastY;
        double dz = z - lastZ;
        reset = !initialized || age < lastAge || age - lastAge > 10 || dx * dx + dy * dy + dz * dz > 64;
        float diveTarget = diveTarget(fallFlying, crouching, velocityY, speed);
        if (reset) {
            crouch = crouching ? 1 : 0;
            walk = walkTarget;
            flight = fallFlying ? 1 : 0;
            this.falling = falling ? 1 : 0;
            dive = diveTarget;
            dtTicks = 0;
        } else {
            float dt = Math.max(0f, Math.min(0.1f, (age - lastAge) * 0.05f));
            float a = 1 - (float) Math.exp(-dt / 0.13f);
            float b = 1 - (float) Math.exp(-dt / 0.19f);
            crouch += ((crouching ? 1 : 0) - crouch) * a;
            flight += ((fallFlying ? 1 : 0) - flight) * a;
            this.falling += ((falling ? 1 : 0) - this.falling) * a;
            walk += (walkTarget - walk) * b;
            dive += (diveTarget - dive) * (1 - (float) Math.exp(-dt / DIVE_SECONDS));
            dtTicks = dt * 20;
        }
        this.age = age;
        this.fallFlying = fallFlying;
        this.fallFlyingTicks = fallFlyingTicks;
        lastAge = age;
        lastX = x;
        lastY = y;
        lastZ = z;
        initialized = true;
        updateBoost(boosted);
    }

    /** Firework power strokes: fast attack, slow release, one stroke every 11 ticks. */
    private void updateBoost(boolean boosted) {
        float target = boosted ? 1 : 0;
        if (reset) {
            boost = target;
            boostPhase = 0;
            return;
        }
        float tau = target > boost ? 0.08f : 0.5f;
        boost += (target - boost) * (1 - (float) Math.exp(-dtTicks * 0.05f / tau));
        if (!boosted && boost < 0.001f) {
            boost = 0;
            boostPhase = 0;
            return;
        }
        boostPhase = (boostPhase + dtTicks * (TWO_PI / 11)) % TWO_PI;
    }

    /** The owner's tick count when this wearer was last drawn, for forgetting wearers that left. */
    public long lastSeenTick() {
        return lastSeenTick;
    }

    public void markSeen(long tick) {
        lastSeenTick = tick;
    }

    void advanceDragon(float radiansPerTick) {
        dragonPhase = (dragonPhase + dtTicks * radiansPerTick) % TWO_PI;
    }

    /** Flight weight that opens over the first 10 ticks of gliding, in step with vanilla's body pitch. */
    float rampedFlight() {
        if (!fallFlying) {
            return flight;
        }
        return flight * clamp01(fallFlyingTicks * fallFlyingTicks / 100f);
    }

    /**
     * Where vanilla's elytra roll heads, as 0 (gliding level) to 1 (falling straight down). Outside flight it rests
     * at a dive; that only shows while the flight weight fades out.
     */
    private static float diveTarget(boolean fallFlying, boolean crouching, double velocityY, double speed) {
        if (fallFlying) {
            return velocityY < 0 && speed > 0 ? (float) Math.pow(-velocityY / speed, 1.5) : 0;
        }
        return crouching ? 0.6f : 1;
    }

    static float clamp01(float value) {
        return Math.max(0f, Math.min(1f, value));
    }
}
