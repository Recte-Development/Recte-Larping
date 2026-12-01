package cc.recte.module.impl.cosmetic;

import java.util.Random;

/**
 * The Pets companion: where it is, how it moves and what it draws. It springs after an anchor beside, around or
 * behind your eyes, keeps out of walls, turns toward where it goes, hops and spins when you swing, flinches when you
 * are hurt, and drops sparks. Advance it once per rendered frame, then emit what that frame holds. Times are seconds
 * of game time; positions are world coordinates; yaws are radians, 0 facing +Z.
 */
public final class PetCompanion {
    private static final long SEED = 1279349328L;
    private static final double TWO_PI = Math.PI * 2;
    private static final double LOOK_AWAY_COS = Math.cos(Math.toRadians(28));
    /** The reference blurs its glow pass and adds it at this strength; Recte adds it unblurred instead. */
    private static final float GLOW_INTENSITY = 0.55f;

    private final Random random = new Random(SEED);
    private final SparkTrail sparks = new SparkTrail();
    private final double[] hit = new double[3];
    private Object level;
    private Object player;
    private PetStyle style;
    private boolean realism;
    private boolean placed;
    private double petX;
    private double petY;
    private double petZ;
    private double velocityX;
    private double velocityY;
    private double velocityZ;
    private double facingYaw = Double.NaN;
    private double bodyYaw;
    private double bodyPitch;
    private double gazeYaw;
    private double gazePitch;
    private double hurtReaction;
    private double excitement;
    private double swingProgress = 1;
    private boolean wasSwinging;
    private int lastSwingTime;
    private int lastHurtTime;
    private double wingPhase;
    private double wingSpeed = 6.5;
    private double flightBlend;
    private double sparkDebt;
    private double time;
    private double lastSeconds = Double.NaN;

    private double centerX;
    private double centerY;
    private double centerZ;
    private double scale;
    private double speed;
    private double spin;
    private double wings;
    private double shadowY;
    private float shadowAlpha;
    private boolean shown;

    /** What the version reads from the game for one frame. */
    public static final class Scene {
        public Object level;
        public Object player;
        public double eyeX;
        public double eyeY;
        public double eyeZ;
        /** Blocks per tick. */
        public double motionX;
        public double motionY;
        public double motionZ;
        /** Where you look, lerped. */
        public double viewYaw;
        public double lookX;
        public double lookY;
        public double lookZ;
        /** What the crosshair rests on, or a point six blocks ahead when it rests on nothing. */
        public double targetX;
        public double targetY;
        public double targetZ;
        /** The use or attack key is held. */
        public boolean usingOrAttacking;
        public int hurtTime;
        public boolean swinging;
        /** Restarts whenever a new swing begins. */
        public int swingTime;
        public boolean firstPerson;
        public BlockClip blocks;
    }

    /** Where it sits relative to you. */
    public enum Position {
        SHOULDER("Shoulder"), ORBIT("Orbit"), BEHIND("Behind");

        private final String label;

        Position(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }

        public static Position byLabel(String label) {
            for (Position position : values()) {
                if (position.label.equals(label)) {
                    return position;
                }
            }
            return SHOULDER;
        }
    }

    /** Starts over: the pet appears at its anchor on the next frame. Its heading is kept. */
    public void reset() {
        level = null;
        player = null;
        style = null;
        placed = false;
        velocityX = velocityY = velocityZ = 0;
        facingYaw = Double.NaN;
        gazeYaw = gazePitch = 0;
        hurtReaction = excitement = 0;
        swingProgress = 1;
        wasSwinging = false;
        lastSwingTime = 0;
        lastHurtTime = 0;
        wingPhase = 0;
        wingSpeed = 6.5;
        flightBlend = 0;
        sparkDebt = 0;
        time = 0;
        lastSeconds = Double.NaN;
        sparks.clear();
        shown = false;
        random.setSeed(SEED);
    }

    /** Excites the pet, as an accepted speech bubble does; only the Ghost shows it. */
    public void excite(double amount) {
        excitement = Math.max(excitement, amount);
    }

    /**
     * Advances the pet to this frame; returns whether it shows, which it does not in first person unless
     * {@code inFirstPerson}. It keeps moving while hidden.
     *
     * @param scale the pet's size, Tung Tung Tung Sahur's extra 1.2 included
     * @param sparkColor the color new sparks take
     */
    public boolean update(double seconds, Scene scene, PetStyle style, boolean realism, double scale,
            Position position, boolean sparkTrail, boolean inFirstPerson, int sparkColor) {
        if (scene.level != level || scene.player != player || style != this.style || realism != this.realism) {
            reset();
            level = scene.level;
            player = scene.player;
            this.style = style;
            this.realism = realism;
        }
        boolean sahur = style == PetStyle.SAHUR;
        double dt = Double.isNaN(lastSeconds) ? 0 : Math.max(0, Math.min(0.1, seconds - lastSeconds));
        lastSeconds = seconds;
        time += dt;
        this.scale = scale;

        if (Double.isNaN(facingYaw)) {
            facingYaw = scene.viewYaw;
        }
        if (Math.sqrt(scene.motionX * scene.motionX + scene.motionZ * scene.motionZ) * 20 > 1) {
            facingYaw += wrap(Math.atan2(-scene.motionX, scene.motionZ) - facingYaw) * Math.min(1, 3 * dt);
        } else if (scene.usingOrAttacking && placed) {
            double toX = petX - scene.eyeX;
            double toY = petY - scene.eyeY;
            double toZ = petZ - scene.eyeZ;
            double distance = Math.sqrt(toX * toX + toY * toY + toZ * toZ);
            if (distance > 0.001 && distance < 6
                    && (toX * scene.lookX + toY * scene.lookY + toZ * scene.lookZ) / distance > LOOK_AWAY_COS) {
                facingYaw += wrap(scene.viewYaw - facingYaw) * Math.min(1, 6 * dt);
            }
        }
        double forwardX = -Math.sin(facingYaw);
        double forwardZ = Math.cos(facingYaw);
        double rightX = -forwardZ;
        double rightZ = forwardX;

        double anchorX;
        double anchorY;
        double anchorZ;
        switch (position) {
            case ORBIT:
                anchorX = scene.eyeX + Math.cos(0.9 * time) * 1.3 * scale;
                anchorY = scene.eyeY - 0.15 + 0.15 * Math.sin(1.7 * time);
                anchorZ = scene.eyeZ + Math.sin(0.9 * time) * 1.3 * scale;
                break;
            case BEHIND:
                anchorX = scene.eyeX - forwardX * 1.4 * scale + rightX * 0.35;
                anchorY = scene.eyeY - 0.95;
                anchorZ = scene.eyeZ - forwardZ * 1.4 * scale + rightZ * 0.35;
                break;
            default:
                anchorX = scene.eyeX + rightX * 0.72 * scale - forwardX * 0.35;
                anchorY = scene.eyeY + 0.28 * scale;
                anchorZ = scene.eyeZ + rightZ * 0.72 * scale - forwardZ * 0.35;
                break;
        }
        if (scene.blocks.clip(scene.eyeX, scene.eyeY, scene.eyeZ, anchorX, anchorY, anchorZ, false, hit)) {
            double[] back = PetShapes.normalized(anchorX - scene.eyeX, anchorY - scene.eyeY, anchorZ - scene.eyeZ);
            anchorX = hit[0] - back[0] * 0.3 * scale;
            anchorY = hit[1] - back[1] * 0.3 * scale;
            anchorZ = hit[2] - back[2] * 0.3 * scale;
        }
        double dx = petX - anchorX;
        double dy = petY - anchorY;
        double dz = petZ - anchorZ;
        if (!placed || dx * dx + dy * dy + dz * dz > 400) {
            petX = anchorX;
            petY = anchorY;
            petZ = anchorZ;
            placed = true;
            velocityX = velocityY = velocityZ = 0;
            sparks.clear();
        }

        if (!sahur && scene.hurtTime > lastHurtTime && scene.hurtTime >= 6) {
            hurtReaction = 1;
            double[] away = PetShapes.normalized(petX - scene.eyeX, petY - scene.eyeY, petZ - scene.eyeZ);
            velocityX += away[0] * 2.5;
            velocityY += away[1] * 2.5;
            velocityZ += away[2] * 2.5;
        }
        lastHurtTime = scene.hurtTime;
        hurtReaction = Math.max(0, hurtReaction - 1.6 * dt);
        excitement = Math.max(0, excitement - dt);
        if (scene.swinging && (!wasSwinging || scene.swingTime < lastSwingTime)) {
            excitement = Math.max(excitement, 1.1);
            swingProgress = 0;
        }
        wasSwinging = scene.swinging;
        lastSwingTime = scene.swingTime;
        swingProgress = Math.min(1, swingProgress + dt / 0.65);

        double damping = Math.pow(0.004, dt);
        velocityX = (velocityX + (anchorX - petX) * 26 * dt) * damping;
        velocityY = (velocityY + (anchorY - petY) * 26 * dt) * damping;
        velocityZ = (velocityZ + (anchorZ - petZ) * 26 * dt) * damping;
        petX += velocityX * dt;
        petY += velocityY * dt;
        petZ += velocityZ * dt;
        speed = Math.sqrt(velocityX * velocityX + velocityY * velocityY + velocityZ * velocityZ);
        double yawTarget = speed > 0.6 ? Math.atan2(-velocityX, velocityZ) : facingYaw;
        bodyYaw += wrap(yawTarget - bodyYaw) * Math.min(1, 6 * dt);
        bodyPitch += (Math.max(-0.6, Math.min(0.6, -velocityY * 0.35)) - bodyPitch) * Math.min(1, 5 * dt);
        double hop = !sahur && swingProgress < 1 ? Math.sin(swingProgress * Math.PI) * 0.12 * scale : 0;
        centerX = petX;
        centerY = petY + Math.sin(2.1 * time) * 0.05 * scale + hop;
        centerZ = petZ;

        double toTargetX = scene.targetX - centerX;
        double toTargetY = scene.targetY - centerY;
        double toTargetZ = scene.targetZ - centerZ;
        double relativeYaw = wrap(Math.atan2(-toTargetX, toTargetZ) - bodyYaw);
        double relativePitch = -Math.atan2(toTargetY, Math.sqrt(toTargetX * toTargetX + toTargetZ * toTargetZ));
        boolean inFront = Math.abs(relativeYaw) < 1.6;
        double follow = 1 - Math.exp(-4 * dt);
        gazeYaw += ((inFront ? Math.max(-1.1, Math.min(1.1, relativeYaw)) : 0.35 * Math.sin(0.6 * time)) - gazeYaw)
                * follow;
        gazePitch += ((inFront ? Math.max(-0.6, Math.min(0.6, relativePitch)) : 0) - gazePitch) * follow;

        flightBlend += (Math.max(0, Math.min(1, (speed - 2.5) / 3)) - flightBlend) * Math.min(1, 3 * dt);
        wingSpeed += (6.5 + Math.min(speed, 2.5) * 0.6 - 3 * flightBlend - wingSpeed) * Math.min(1, 2 * dt);
        wingPhase = (wingPhase + dt * wingSpeed) % TWO_PI;
        wings = Math.sin(wingPhase) * (1 - 0.75 * flightBlend) + 0.15 * flightBlend;

        shown = !(scene.firstPerson && !inFirstPerson);
        if (!shown) {
            return false;
        }
        sparks.expire(time);
        if (sparkTrail && dt > 0) {
            sparkDebt += dt * (15 + Math.min(36, speed * 18));
            while (sparkDebt >= 1) {
                sparkDebt -= 1;
                sparks.add(centerX, centerY, centerZ, 0.06 * scale, time, sparkColor, random);
            }
        }
        if (!sparkTrail) {
            sparks.clear();
            sparkDebt = 0;
        }
        shadowAlpha = 0;
        if (scene.blocks.clip(centerX, centerY, centerZ, centerX, centerY - GroundShadow.REACH, centerZ, true, hit)) {
            shadowY = hit[1] + 0.012;
            shadowAlpha = GroundShadow.alpha(centerY - shadowY);
        }
        spin = swingProgress < 1 ? (1 - Math.pow(1 - swingProgress, 3)) * TWO_PI : 0;
        return true;
    }

    /** The soft ring of shadow under the pet, untextured. */
    public void emitShadow(QuadSink sink, double cameraX, double cameraY, double cameraZ) {
        if (shown && shadowAlpha > 0) {
            GroundShadow.emit(sink, (float) (centerX - cameraX), (float) (shadowY - cameraY),
                    (float) (centerZ - cameraZ), (float) (0.18 * scale), (float) (0.16 * scale), shadowAlpha);
        }
    }

    /**
     * The procedural pet as untextured quads. The main pass draws it shaded with its finish; the glow pass draws its
     * body flat in the glow color, at glowStrength, for an additive halo.
     */
    public void emitShapes(QuadSink sink, double cameraX, double cameraY, double cameraZ, boolean glowPass,
            PetFinish finish, int body, int glow, double glowStrength) {
        float x = (float) (centerX - cameraX);
        float y = (float) (centerY - cameraY);
        float z = (float) (centerZ - cameraZ);
        double[] view = PetShapes.normalized(-x, -y, -z);
        Affine rotation = new Affine().rotateY((float) (-bodyYaw + spin)).rotateX((float) bodyPitch);
        PetFinish drawn = realism ? PetFinish.MATTE : finish;
        QuadSink target = glowPass
                ? (vx, vy, vz, u, v, argb) -> sink.vertex(vx, vy, vz, u, v, Argb.scaleAlpha(argb, GLOW_INTENSITY))
                : sink;
        PetShapes shapes = new PetShapes(target, x, y, z, rotation, (float) scale, glowPass, drawn, view[0], view[1],
                view[2]);
        int b = glowPass ? PetFinish.mulAlpha(glow, glowStrength * 0.6) : body;
        int g = glowPass ? PetFinish.mulAlpha(glow, glowStrength) : glow;
        PetModels.draw(style, shapes, time, realism, finish, b, g, wings, gazeYaw, gazePitch,
                Math.max(excitement, hurtReaction), speed);
    }

    /** Tung Tung Tung Sahur as textured triangles, each repeating its last corner. */
    public void emitSahur(PetMesh mesh, QuadSink sink, double cameraX, double cameraY, double cameraZ) {
        Affine transform = new Affine()
                .translate((float) (centerX - cameraX), (float) (centerY - cameraY), (float) (centerZ - cameraZ))
                .rotateY((float) -bodyYaw)
                .scale((float) scale);
        mesh.emit(sink, transform);
    }

    public boolean hasSparks() {
        return shown && !sparks.isEmpty();
    }

    /** The sparks as star sprites; see {@link SparkTrail#emit}. */
    public void emitSparks(QuadSink sink, double cameraX, double cameraY, double cameraZ, float[] right, float[] up,
            float strength, float spread, float opacity) {
        sparks.emit(sink, cameraX, cameraY, cameraZ, right, up, time, scale, strength, spread, opacity);
    }

    /** Where the speech bubble's tail points: just above the pet. */
    public double labelX() {
        return centerX;
    }

    public double labelY() {
        return centerY + 0.32 * scale;
    }

    public double labelZ() {
        return centerZ;
    }

    double centerX() {
        return centerX;
    }

    double centerY() {
        return centerY;
    }

    double centerZ() {
        return centerZ;
    }

    int sparkCount() {
        return sparks.size();
    }

    static double wrap(double angle) {
        return Math.atan2(Math.sin(angle), Math.cos(angle));
    }
}
