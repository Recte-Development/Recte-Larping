package cc.recte.module.impl.player;

/**
 * Item Physic's pose for one dropped item, advanced once per frame. The item tumbles while it falls, settles onto its
 * flat side once it lands (block items onto a face), and rocks while it floats or sinks in water. Each change eases
 * in over a couple of ticks instead of snapping, so landings and bounces read as motion.
 *
 * <p>Sizes are in blocks and describe the item model as the version draws dropped items: depth along the model's
 * thin axis, height along its up axis. Models at most 1/16 deep count as flat, as in vanilla.
 */
public final class DroppedItemMotion {
    private static final float FLAT_DEPTH = 1 / 16f;
    // Keeps a resting item just clear of the ground so the two never depth-fight.
    private static final float GROUND_GAP = 0.01f;
    private static final float SETTLE_TICKS = 2;
    // A longer gap between frames, such as the item being out of view, counts as this long.
    private static final float MAX_STEP_TICKS = 5;
    private static final float FACING_SCALE = 1.1f;
    // Salts for unit(), spaced so that no two random numbers share one.
    private static final int PITCH_SALT = 0;
    private static final int YAW_SALT = 2;
    private static final int ROLL_SALT = 4;
    private static final int DRIFT_SALT = 6;
    private static final int COPY_SALT = 8;
    private static final Transform TRANSFORM = new Transform();

    private float seed;
    private boolean facesCamera;
    private boolean flat;
    private float copyStep;
    private float lift;
    private float yaw;
    private float pitch;
    private float roll;
    private float lastTicks = Float.NaN;

    /**
     * Moves the pose on to the given time. Ticks is the item's age in ticks including the partial tick, and seed its
     * random hover phase, which gives each item its own turn, tumble and pile.
     */
    public void update(float ticks, boolean onGround, boolean inWater, boolean facesCamera, float depth, float height,
                       float seed) {
        this.seed = seed;
        this.facesCamera = facesCamera;
        flat = depth <= FLAT_DEPTH;
        copyStep = flat ? depth * 1.5f : 0.03f;
        boolean floating = inWater && !onGround;
        float restLift = GROUND_GAP + (facesCamera ? height * FACING_SCALE : flat ? depth : height) / 2;
        float targetLift = floating ? restLift + 0.02f * sin(ticks * 0.11f + seed) : restLift;
        float restPitch = flat ? 90 : 0;

        boolean firstFrame = Float.isNaN(lastTicks);
        float elapsed = Math.max(0, Math.min(ticks - lastTicks, MAX_STEP_TICKS));
        lastTicks = ticks;
        if (firstFrame) {
            lift = targetLift;
            yaw = (float) Math.toDegrees(seed);
            pitch = restPitch;
            roll = 0;
            return;
        }

        float blend = 1 - (float) Math.exp(-elapsed / SETTLE_TICKS);
        lift += (targetLift - lift) * blend;
        if (facesCamera) {
            return;
        }
        if (onGround || floating) {
            float rock = floating ? 1 : 0;
            // A flat item lies flat on either side, and its roll turns it within the ground plane, so only pitch
            // settles. A block item settles onto whichever face is nearest.
            pitch = approach(pitch, restPitch + rock * 6 * sin(ticks * 0.18f + seed), flat ? 180 : 90, blend);
            if (!flat) {
                roll = approach(roll, rock * 5 * sin(ticks * 0.13f + 2 * seed), 90, blend);
            }
            if (floating) {
                yaw = (yaw + rate(DRIFT_SALT, 0.4f, 1.2f) * elapsed) % 360;
            }
        } else {
            pitch = (pitch + rate(PITCH_SALT, 12, 20) * elapsed) % 360;
            yaw = (yaw + rate(YAW_SALT, 3, 8) * elapsed) % 360;
            roll = (roll + rate(ROLL_SALT, 4, 10) * elapsed) % 360;
        }
    }

    /**
     * The transform from the item entity's position to the centre of the model, for copy {@code index} of those
     * vanilla draws for the stack size. Camera angles are in degrees, yaw as Minecraft measures it and pitch positive
     * looking down; only 2D uses them. Returns a shared transform, valid until the next call.
     */
    public Transform copy(int index, float cameraYaw, float cameraPitch) {
        Transform out = TRANSFORM.identity();
        if (facesCamera) {
            out.translate(0, lift, 0)
                    .rotateY(180 - cameraYaw)
                    .rotateX(-cameraPitch)
                    .scale(FACING_SCALE, FACING_SCALE, 1);
            // Later copies fan out toward the camera, as vanilla stacks flat items.
            return index == 0 ? out
                    : out.translate(jitter(index, 0) * 0.075f, jitter(index, 1) * 0.075f, index * copyStep);
        }
        if (index == 0) {
            return out.translate(0, lift, 0).rotateY(yaw).rotateX(pitch).rotateZ(roll);
        }
        // Later copies pile up on the first, scattered and turned.
        float spread = flat ? 0.075f : 0.15f;
        float twist = unit(COPY_SALT + index * 4 + 2) * 360;
        return out.translate(jitter(index, 0) * spread, lift + index * copyStep, jitter(index, 1) * spread)
                .rotateY(yaw + twist)
                .rotateX(pitch)
                .rotateZ(roll);
    }

    /** Moves the angle toward the nearest angle that differs from the target by whole periods. */
    private static float approach(float angle, float target, float period, float blend) {
        float nearest = target + period * Math.round((angle - target) / period);
        return angle + (nearest - angle) * blend;
    }

    /** Degrees per tick between min and max, with a random direction; the same every frame for this item. */
    private float rate(int salt, float min, float max) {
        float speed = min + (max - min) * unit(salt);
        return unit(salt + 1) < 0.5f ? -speed : speed;
    }

    private float jitter(int index, int axis) {
        return unit(COPY_SALT + index * 4 + axis) * 2 - 1;
    }

    /** A random number in [0, 1) fixed by this item's seed and the salt. */
    private float unit(int salt) {
        int hash = Float.floatToIntBits(seed) * 0x9E3779B9 + salt * 0x85EBCA6B;
        hash ^= hash >>> 16;
        hash *= 0x7FEB352D;
        hash ^= hash >>> 15;
        hash *= 0x846CA68B;
        hash ^= hash >>> 16;
        return (hash >>> 8) / (float) (1 << 24);
    }

    private static float sin(float radians) {
        return (float) Math.sin(radians);
    }
}
