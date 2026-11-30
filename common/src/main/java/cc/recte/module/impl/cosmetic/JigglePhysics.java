package cc.recte.module.impl.cosmetic;

/**
 * One player's jiggle: four damped springs, for the chest's bounce and sway and the butt's, kicked once per game
 * tick by the change in the body's velocity (inertia) and by getting hit, and read between ticks without changing
 * them. Both breasts share the chest springs and both cheeks the butt springs.
 */
public final class JigglePhysics {
    /** Indexes into the motion array {@link #sample} fills; bounces and the butt sway are in model pixels. */
    public static final int CHEST_BOUNCE = 0;
    public static final int CHEST_SWAY = 1;
    public static final int BUTT_BOUNCE = 2;
    public static final int BUTT_SWAY = 3;
    /** How much of its leg's swing each cheek turns with. */
    public static final int LEG_FOLLOW = 4;
    public static final int MOTION_SIZE = 5;

    private static final float TICK_SECONDS = 0.05f;
    /** Blocks moved per tick to spring units. */
    private static final float GAIN = 1.92f;
    private static final float MAX_KICK = 40f;
    private static final float HIT_BOUNCE = 22f;
    private static final float HIT_SWAY = 11f;
    private static final float CROUCH_DROP = -1.2f;
    /** Longer gaps, such as while the player was out of view, restart the springs at rest. */
    private static final int MAX_GAP_TICKS = 10;
    /** Moving further than 2 blocks in a tick is a teleport, which restarts them too. */
    private static final double MAX_MOVE_SQUARED = 4.0;

    private final Spring chestBounce = new Spring(3.1f, 0.17f);
    private final Spring chestSway = new Spring(3.1f, 0.17f);
    private final Spring buttBounce = new Spring(3.5f, 0.24f);
    private final Spring buttSway = new Spring(3.5f, 0.24f);
    private final Spring[] springs = {chestBounce, chestSway, buttBounce, buttSway};
    private boolean initialized;
    private int lastTick;
    private int lastHurtTime;
    private float lastBob;
    private float lastCrouch;
    private float lastBounceVelocity;
    private float lastSwayVelocity;

    /**
     * Advances the springs to the entity's current tick; later calls in the same tick do nothing. Takes the entity's
     * tick values, not interpolated ones: dx, dy and dz are the blocks it moved since the last tick, bodyYaw is in
     * degrees, walkSpeed and walkPosition are vanilla's walk animation speed and position (limb swing amount and
     * limb swing), and a rise in hurtTime is a hit.
     */
    public void update(int tick, double dx, double dy, double dz, float bodyYaw, float walkSpeed,
                       float walkPosition, boolean crouching, int hurtTime) {
        if (!initialized || tick < lastTick || tick - lastTick > MAX_GAP_TICKS
                || dx * dx + dy * dy + dz * dz > MAX_MOVE_SQUARED) {
            if (initialized && tick == lastTick) {
                return;
            }
            initialized = true;
            lastTick = tick;
            lastHurtTime = hurtTime;
            lastBob = bob(walkSpeed, walkPosition);
            lastCrouch = crouching ? CROUCH_DROP : 0f;
            lastBounceVelocity = GAIN * (float) dy;
            lastSwayVelocity = GAIN * forward(dx, dz, bodyYaw);
            for (Spring spring : springs) {
                spring.reset();
            }
            return;
        }
        if (tick == lastTick) {
            return;
        }
        // Ticks without an update, while the player was not drawn, pass without kicks.
        while (lastTick < tick - 1) {
            step();
            lastTick++;
        }
        float bob = bob(walkSpeed, walkPosition);
        float crouch = crouching ? CROUCH_DROP : 0f;
        float bounceVelocity = GAIN * (float) dy + (bob - lastBob) + (crouch - lastCrouch);
        float swayVelocity = GAIN * forward(dx, dz, bodyYaw);
        boolean hit = hurtTime > lastHurtTime;
        lastHurtTime = hurtTime;
        lastBob = bob;
        lastCrouch = crouch;
        step();
        kick(chestBounce, buttBounce, bounceVelocity - lastBounceVelocity);
        kick(chestSway, buttSway, swayVelocity - lastSwayVelocity);
        lastBounceVelocity = bounceVelocity;
        lastSwayVelocity = swayVelocity;
        if (hit) {
            chestBounce.velocity += HIT_BOUNCE;
            buttBounce.velocity += HIT_BOUNCE;
            chestSway.velocity -= HIT_SWAY;
            buttSway.velocity += HIT_SWAY;
        }
        lastTick = tick;
    }

    /**
     * Fills motion, {@link #MOTION_SIZE} long, for a frame partialTick into the current tick. The strength scales
     * the output, which eases into a limit per spring.
     */
    public void sample(float partialTick, float strength, float[] motion) {
        float t = Math.max(0f, Math.min(1f, partialTick)) * TICK_SECONDS;
        motion[CHEST_BOUNCE] = soften(chestBounce.peek(t), 1.1f, strength);
        motion[CHEST_SWAY] = soften(chestSway.peek(t), 0.8f, strength);
        motion[BUTT_BOUNCE] = soften(buttBounce.peek(t), 1.1f, strength);
        motion[BUTT_SWAY] = soften(buttSway.peek(t), 0.55f, strength);
        motion[LEG_FOLLOW] = 0.25f * Math.min(strength, 1.6f);
    }

    private void step() {
        for (Spring spring : springs) {
            spring.step(TICK_SECONDS);
        }
    }

    /** The shapes lag behind the body: their velocity changes by minus the body's, per second. */
    private static void kick(Spring chest, Spring butt, float velocityChange) {
        float kick = Math.max(-MAX_KICK, Math.min(MAX_KICK, -velocityChange / TICK_SECONDS));
        chest.velocity += kick;
        butt.velocity += kick;
    }

    /** The walk bob, twice per stride. */
    private static float bob(float walkSpeed, float walkPosition) {
        return 0.5f * Math.min(1f, walkSpeed) * Math.abs((float) Math.sin(walkPosition * 0.6662f));
    }

    /** Blocks moved along the body's facing. */
    private static float forward(double dx, double dz, float bodyYaw) {
        float yaw = (float) Math.toRadians(bodyYaw);
        return (float) (-dx * Math.sin(yaw) + dz * Math.cos(yaw));
    }

    private static float soften(float offset, float limit, float strength) {
        return strength * limit * (float) Math.tanh(offset / limit);
    }

    /** An underdamped spring advanced by its exact solution, so steps of any length add no error. */
    private static final class Spring {
        private final float naturalFrequency;
        private final float decay;
        private final float dampedFrequency;
        private float offset;
        private float velocity;

        Spring(float hertz, float damping) {
            naturalFrequency = (float) (Math.PI * 2 * hertz);
            decay = damping * naturalFrequency;
            dampedFrequency = naturalFrequency * (float) Math.sqrt(1f - damping * damping);
        }

        /** The offset t seconds from now. */
        float peek(float t) {
            float envelope = (float) Math.exp(-decay * t);
            return envelope * (offset * (float) Math.cos(dampedFrequency * t)
                    + (velocity + decay * offset) / dampedFrequency * (float) Math.sin(dampedFrequency * t));
        }

        void step(float t) {
            float envelope = (float) Math.exp(-decay * t);
            float cos = (float) Math.cos(dampedFrequency * t);
            float sin = (float) Math.sin(dampedFrequency * t);
            float nextOffset = envelope * (offset * cos + (velocity + decay * offset) / dampedFrequency * sin);
            float nextVelocity = envelope * (velocity * cos
                    - (decay * velocity + naturalFrequency * naturalFrequency * offset) / dampedFrequency * sin);
            offset = nextOffset;
            velocity = nextVelocity;
            if (Math.abs(offset) < 1e-4f && Math.abs(velocity) < 0.001f) {
                offset = 0f;
                velocity = 0f;
            }
        }

        void reset() {
            offset = 0f;
            velocity = 0f;
        }
    }
}
