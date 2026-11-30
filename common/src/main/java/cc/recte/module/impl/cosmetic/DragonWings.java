package cc.recte.module.impl.cosmetic;

/**
 * Ender Dragon wings: the vanilla dragon's wing and wing-tip parts, hinged on the upper back at 0.15 of the
 * dragon's scale, flapping slowly at rest and faster when walking or falling.
 */
public final class DragonWings {
    /** In the minecraft namespace. */
    public static final String TEXTURE = "textures/entity/enderdragon/dragon.png";

    private static final float TWO_PI = (float) (Math.PI * 2);
    private static final double GOLDEN_RATIO_FRACTION = 0.6180339887498949;

    private DragonWings() {
    }

    /** Advances the wearer's flap, so call it once per wearer per frame. */
    public static Pose pose(WingMotion motion, int entityId, float size, boolean crouching) {
        float flight = WingMotion.clamp01(motion.rampedFlight());
        float walk = WingMotion.clamp01(motion.walk);
        float crouch = WingMotion.clamp01(motion.crouch);
        float falling = WingMotion.clamp01(motion.falling);
        float restSpeed = TWO_PI / 50 * (1 + 0.45f * walk + 1.1f * falling) * (1 - 0.25f * crouch);
        motion.advanceDragon(lerp(restSpeed, TWO_PI / 64, flight));
        // Offset each wearer's phase by its id so nearby wings do not flap in step.
        double turns = entityId * GOLDEN_RATIO_FRACTION;
        float phase = motion.dragonPhase + (float) (turns - Math.floor(turns)) * TWO_PI;

        float x = lerp(lerp(-85, -78, walk), -85, flight);
        float y = lerp(-12 - 6 * walk - 10 * crouch - 4 * falling * (1 - walk), -8, flight);
        float z = lerp(-28 + 16 * crouch, -4, flight);
        float tip = lerp(-6 + 6 * walk + 2 * crouch, -5, flight);
        float amplitude = lerp((0.16f + 0.06f * walk + 0.3f * falling * (1 - 0.35f * walk)) * (1 - 0.6f * crouch),
                0.1f, flight);

        float wingX = LuminousWings.radians(x) - LuminousWings.cos(phase) * 0.2f * amplitude;
        float wingY = LuminousWings.radians(y) + LuminousWings.sin(phase - 0.6f) * 0.24f * amplitude;
        float wingZ = LuminousWings.radians(z) - (LuminousWings.sin(phase) + 0.125f) * 0.8f * amplitude;
        float tipZ = LuminousWings.radians(tip) - (LuminousWings.sin(phase + 2) + 0.5f) * 0.75f * 0.6f * amplitude;

        float dive = WingMotion.clamp01(motion.dive) * flight;
        float boost = WingMotion.clamp01(motion.boost) * flight;
        wingY -= LuminousWings.radians(34 * dive + boost * (14 + 13 * LuminousWings.sin(motion.boostPhase)));
        wingZ += LuminousWings.radians(10 * dive);
        tipZ += LuminousWings.radians(-20 * dive + 14 * boost * LuminousWings.cos(motion.boostPhase - 0.55f));

        float scale = 0.15f * size;
        // The hinge sits behind the torso far enough to clear the rotated wing bone.
        return new Pose(wingX, wingY, wingZ, tipZ, 2.25f / 16, (crouching ? 4.2f : 3.4f) / 16,
                (2.1f + 4 * (float) Math.sqrt(2) * scale) / 16, scale);
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    /**
     * Rotations in radians for the dragon's left wing (pivot moved to the hinge) and its tip; the right wing uses
     * (wingX, -wingY, -wingZ) and -tipZ. The left hinge is at (hingeX, hingeY, hingeZ) in the body part's frame and
     * the right one at (-hingeX, hingeY, hingeZ); the parts are scaled by scale there.
     */
    public static final class Pose {
        public final float wingX;
        public final float wingY;
        public final float wingZ;
        public final float tipZ;
        public final float hingeX;
        public final float hingeY;
        public final float hingeZ;
        public final float scale;

        Pose(float wingX, float wingY, float wingZ, float tipZ, float hingeX, float hingeY, float hingeZ, float scale) {
            this.wingX = wingX;
            this.wingY = wingY;
            this.wingZ = wingZ;
            this.tipZ = tipZ;
            this.hingeX = hingeX;
            this.hingeY = hingeY;
            this.hingeZ = hingeZ;
            this.scale = scale;
        }
    }
}
