package cc.recte.module.impl.cosmetic;

/**
 * The silicone case's flex: an under-damped spring kicked by each swing, plus a sway while walking. The case bends
 * above its base along an arc whose tip angle in radians is the bend's length, capped at 1.25.
 */
final class SiliconeBend {
    private static final double OMEGA = 19;
    private static final double DECAY = 6;
    /** A kick has died down after this long. */
    private static final double RING_SECONDS = 1.2;
    /** The case bends above this height. */
    private static final float BASE = 0.095f;
    /** From the base up to the top of the case, at 0.55. */
    private static final float LENGTH = 0.455f;

    private Object token;
    private boolean lastTriggered;
    private int lastIndex;
    private double kickTime;
    private double kickPosition;
    private double kickVelocity;

    void reset() {
        token = null;
        lastTriggered = false;
        kickPosition = kickVelocity = 0;
    }

    /**
     * The spring's position at time; triggered is whether this hand swings. A swing that starts, or restarts with
     * a lower swing index, kicks the spring from where it is.
     */
    float update(Object token, boolean triggered, int index, double time) {
        boolean fresh = token != this.token;
        if (fresh) {
            reset();
            this.token = token;
        }
        boolean kick = triggered && (fresh ? index <= 0 : !lastTriggered || index < lastIndex);
        lastTriggered = triggered;
        lastIndex = index;
        double elapsed = Math.max(0, time - kickTime);
        double position = 0;
        double velocity = 0;
        if (elapsed < RING_SECONDS && !(kickPosition == 0 && kickVelocity == 0)) {
            double envelope = Math.exp(-DECAY * elapsed);
            double cos = Math.cos(OMEGA * elapsed);
            double sin = Math.sin(OMEGA * elapsed);
            double k = (kickVelocity + DECAY * kickPosition) / OMEGA;
            position = envelope * (kickPosition * cos + k * sin);
            velocity = envelope * OMEGA * (k * cos - kickPosition * sin) - DECAY * position;
        }
        if (kick) {
            kickPosition = position;
            kickVelocity = Math.max(-42, Math.min(42, velocity + 34));
            kickTime = time;
        }
        return (float) Math.max(-1.2, Math.min(1.2, position));
    }

    /**
     * The bend as (x, z) from the spring position and the walk cycle; speed is the walk animation's, 0 while not
     * walking on the ground.
     */
    static float[] sway(float spring, float walkPosition, float walkSpeed) {
        float moving = Math.max(0, Math.min(1, (walkSpeed - 0.025f) / 0.6f));
        return new float[] {-0.8f * spring + 0.62f * moving * (float) Math.sin(walkPosition - 0.7f),
                0.6f * spring + 0.27f * moving * (float) Math.sin(walkPosition * 2 - 1.1f)};
    }

    /**
     * The case bent by the bend vector, mirrored by side, colored by a lavender rim light that brightens where the
     * surface turns away from the camera. Camera is the viewer in the part's frame, or null to light it head-on.
     */
    static void emit(KnifeMesh.Part part, float[] bend, int side, float[] camera, LitQuadSink sink) {
        float length = (float) Math.sqrt(bend[0] * bend[0] + bend[1] * bend[1]);
        boolean bends = length > 1e-5f;
        float kappa = Math.min(length, 1.25f) / LENGTH;
        float dx = bends ? bend[0] / length : 0;
        float dz = bends ? bend[1] / length : 0;
        float[] v = part.vertices;
        float[] position = new float[3];
        float[] normal = new float[3];
        for (int quad = 0; quad < v.length; quad += 32) {
            for (int k = 0; k < 4; k++) {
                int i = quad + KnifeMesh.corner(side, k) * 8;
                position[0] = v[i];
                position[1] = v[i + 1];
                position[2] = v[i + 2];
                normal[0] = v[i + 5];
                normal[1] = v[i + 6];
                normal[2] = v[i + 7];
                if (bends) {
                    bend(position, normal, kappa, dx, dz);
                }
                position[0] *= side;
                normal[0] *= side;
                float facing = 1;
                if (camera != null) {
                    float ex = camera[0] - position[0];
                    float ey = camera[1] - position[1];
                    float ez = camera[2] - position[2];
                    float eye = (float) Math.sqrt(ex * ex + ey * ey + ez * ez);
                    facing = (normal[0] * ex + normal[1] * ey + normal[2] * ez) / eye;
                }
                float rim = 1 - Math.abs(Math.max(-1, Math.min(1, facing)));
                rim *= rim;
                int color = KnifeFinish.pack(0.27f + 0.3f * Math.max(0, Math.min(1, facing * 3)) + 0.4f * rim,
                        0.98f + 0.02f * rim, 0.41f + 0.44f * rim, 0.63f + 0.33f * rim);
                sink.vertex(position[0], position[1], position[2], v[i + 3], v[i + 4], color, normal[0], normal[1],
                        normal[2]);
            }
        }
    }

    /** Bends a point above the base along an arc of curvature kappa toward the unit direction (dx, dz). */
    static void bend(float[] position, float[] normal, float kappa, float dx, float dz) {
        if (position[1] <= BASE || kappa < 1e-5f) {
            return;
        }
        float angle = kappa * (position[1] - BASE);
        float sin = (float) Math.sin(angle);
        float cos = (float) Math.cos(angle);
        float sinHalf = (float) Math.sin(angle * 0.5f);
        float across = dx * position[0] + dz * position[2];
        float shift = 2 * sinHalf * sinHalf / kappa + across * (cos - 1);
        position[0] += dx * shift;
        position[1] = BASE + sin / kappa - across * sin;
        position[2] += dz * shift;
        float normalAcross = dx * normal[0] + dz * normal[2];
        float normalUp = normal[1] / (1 - kappa * across);
        float tilt = normalUp * sin + normalAcross * (cos - 1);
        float nx = normal[0] + dx * tilt;
        float ny = normalUp * cos - normalAcross * sin;
        float nz = normal[2] + dz * tilt;
        float length = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        normal[0] = nx / length;
        normal[1] = ny / length;
        normal[2] = nz / length;
    }
}
