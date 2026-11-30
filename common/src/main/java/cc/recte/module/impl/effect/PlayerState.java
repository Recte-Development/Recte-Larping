package cc.recte.module.impl.effect;

/**
 * The local player as the version saw it at the end of the latest tick. Positions are the feet in world
 * coordinates; the prev fields hold the tick before, for interpolating frames. Velocities are blocks per tick.
 */
public final class PlayerState {
    public int entityId;
    public double x, y, z;
    public double prevX, prevY, prevZ;
    public double motionX, motionY, motionZ;
    /** Degrees, Minecraft convention: 0 faces +Z, 90 faces -X. */
    public float yaw, prevYaw;
    public float bodyYaw, prevBodyYaw;
    public float headYaw;
    public float pitch;
    /** The walk animation: how far the legs have swung, in radians of cycle, and how hard (0 standing, 1 running). */
    public float limbSwing, limbSwingAmount;
    public float width, height, eyeHeight;
    public float fallDistance;
    public boolean onGround;
    public boolean sprinting;
    public boolean sneaking;
    public boolean alive;
    public boolean spectator;
    public boolean inWater;
    public boolean inLava;
    public boolean onLadder;
    public boolean riding;
    /** Creative or spectator flight. */
    public boolean flying;
    /** Elytra flight; always false where the version has no elytra. */
    public boolean gliding;
    /** Ticks left of the red hurt flash: 10 on the tick the player is hurt, 0 when not hurt. */
    public int hurtTime;
    /** Attack cooldown, 0 right after a swing to 1 when fully charged; always 1 on versions without one. */
    public float attackStrength = 1f;
    /** Blinded by a potion effect. */
    public boolean blind;
    /** The player jumped during this tick. */
    public boolean jumped;
    /** The server moved the player during this tick (teleport or position correction). */
    public boolean teleported;

    public double lerpX(float partialTicks) {
        return prevX + (x - prevX) * partialTicks;
    }

    public double lerpY(float partialTicks) {
        return prevY + (y - prevY) * partialTicks;
    }

    public double lerpZ(float partialTicks) {
        return prevZ + (z - prevZ) * partialTicks;
    }

    public float lerpBodyYaw(float partialTicks) {
        return prevBodyYaw + wrapDegrees(bodyYaw - prevBodyYaw) * partialTicks;
    }

    public float lerpYaw(float partialTicks) {
        return prevYaw + wrapDegrees(yaw - prevYaw) * partialTicks;
    }

    /** Horizontal speed in blocks per tick. */
    public double horizontalSpeed() {
        return Math.sqrt(motionX * motionX + motionZ * motionZ);
    }

    static float wrapDegrees(float degrees) {
        float wrapped = degrees % 360f;
        if (wrapped >= 180f) {
            wrapped -= 360f;
        } else if (wrapped < -180f) {
            wrapped += 360f;
        }
        return wrapped;
    }
}
