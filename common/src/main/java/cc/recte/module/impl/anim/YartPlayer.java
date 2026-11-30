package cc.recte.module.impl.anim;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;

/**
 * One Yart hit at a time on the local player: the hit animation, held at its inhale while the key stays down, with
 * a smoke session recording the player. It blends in over 3 ticks and out over 6, and ends early when an emote
 * starts or the player sleeps, swims, glides or uses the main-hand item. Unlike emotes it keeps playing while the
 * player moves.
 */
public final class YartPlayer {
    private static final float BLEND_IN_TICKS = 3f;
    private static final int BLEND_OUT_TICKS = 6;
    private static final Logger LOGGER = LogManager.getLogger(YartPlayer.class);

    private final Map<EmoteProp, Smoke.Model> models = new EnumMap<EmoteProp, Smoke.Model>(EmoteProp.class);
    private final Map<EmoteProp, EmoteAnimation> animations = new EnumMap<EmoteProp, EmoteAnimation>(EmoteProp.class);
    private EmoteProp prop;
    private EmoteAnimation animation;
    private Smoke.Session session;
    private int ticks;
    private boolean stopping;
    private int stopTicks;
    private Object player;
    private Object world;

    /**
     * Starts a hit with the yart or the vape. Returns why it cannot, or null once it plays. {@code emotePlaying} is
     * an emote that is not blending out.
     */
    public String start(EmoteProp prop, EmoteHost host, boolean keyDown, boolean emotePlaying) {
        String refusal = refusal(host, emotePlaying);
        if (refusal != null) {
            return refusal;
        }
        EmoteAnimation animation = animation(prop);
        if (animation == null) {
            return "its animation does not load";
        }
        Smoke.Model model = models.get(prop);
        if (model == null) {
            model = new Smoke.Model(prop, animation);
            models.put(prop, model);
        }
        this.prop = prop;
        this.animation = animation;
        session = new Smoke.Session(model, host.x(), host.y(), host.z());
        if (keyDown) {
            session.startDrawing();
        }
        ticks = 0;
        stopTicks = 0;
        stopping = false;
        player = host.player();
        world = host.world();
        record(host);
        return null;
    }

    private EmoteAnimation animation(EmoteProp prop) {
        EmoteAnimation loaded = animations.get(prop);
        if (loaded == null && !animations.containsKey(prop)) {
            try {
                loaded = EmoteCatalog.bundled(prop.id() + "_hit");
            } catch (IOException | RuntimeException e) {
                LOGGER.warn("Could not load the " + prop.id() + " hit animation", e);
            }
            animations.put(prop, loaded);
        }
        return loaded;
    }

    private static String refusal(EmoteHost host, boolean emotePlaying) {
        if (host.player() == null || !host.isAlive()) {
            return "no living player";
        }
        if (host.spectator()) {
            return "spectator";
        }
        return emotePlaying ? "an emote is playing" : poseRefusal(host);
    }

    private static String poseRefusal(EmoteHost host) {
        if (host.sleeping()) {
            return "sleeping";
        }
        if (host.swimming()) {
            return "swimming";
        }
        if (host.fallFlying()) {
            return "gliding";
        }
        return host.usingMainHand() ? "using the main-hand item" : null;
    }

    /** One client tick; {@code held} is the hit key while the game takes input. Returns whether it inhales. */
    public boolean tick(EmoteHost host, boolean held, boolean emotePlaying) {
        if (animation == null) {
            return false;
        }
        Object current = host.player();
        if (current == null || current != player || host.world() != world || !host.isAlive()) {
            clear("world or player changed");
            return false;
        }
        if (stopping) {
            if (++stopTicks >= BLEND_OUT_TICKS) {
                clear("blend finished");
            }
            return false;
        }
        ticks++;
        if (session.isDrawing()) {
            if (!held) {
                releaseDraw("let go");
            } else if (!session.extendDraw(ticks)) {
                releaseDraw("reached the 60 tick cap");
            }
        }
        record(host);
        float pose = session.pose(ticks);
        String reason = emotePlaying ? "an emote started" : poseRefusal(host);
        if (reason != null) {
            stop(reason);
        } else if (animation.isFinished((int) pose)) {
            stop("hit finished");
        }
        return !stopping && pose >= 10f && pose < 27f;
    }

    private void record(EmoteHost host) {
        session.record(ticks, host.x(), host.y(), host.z(), host.headYaw(), host.scale(), host.crouching(),
                host.motionX(), host.motionY(), host.motionZ());
    }

    private void releaseDraw(String reason) {
        session.endDraw(ticks);
        if (session.extraDraw() > 0) {
            LOGGER.debug("{} draw held {} extra ticks ({}): {}% bigger cloud, exhale {} ticks longer", prop.id(),
                    session.extraDraw(), reason, Math.round(session.drawFraction() * 100), session.exhaleHold());
        }
    }

    /** Blends the hit out. */
    public void stop(String reason) {
        if (animation == null || stopping) {
            return;
        }
        if (session.isDrawing()) {
            releaseDraw(reason);
        }
        stopping = true;
        stopTicks = 0;
        LOGGER.debug("{} hit ended after {} ticks: {}", prop.id(), ticks, reason);
    }

    /** Ends the hit at once. */
    public void clear(String reason) {
        if (animation != null && !stopping) {
            LOGGER.debug("{} hit ended after {} ticks: {}", prop.id(), ticks, reason);
        }
        prop = null;
        animation = null;
        session = null;
        stopping = false;
        player = null;
        world = null;
    }

    /** After a lung collapse mid-hit: the draw ends and the smoke comes out in coughs. */
    public void collapse() {
        if (isActive()) {
            if (session.isDrawing()) {
                releaseDraw("lung collapsed");
            }
            session.collapse();
        }
    }

    /** A hit that is not blending out. */
    public boolean isActive() {
        return animation != null && !stopping;
    }

    public boolean isDrawing() {
        return isActive() && session.isDrawing();
    }

    /** Whether the hit, if one plays, has blown its smoke out: the cough waits for that. */
    public boolean hasExhaled() {
        return !isActive() || session.pose(ticks) >= 33f;
    }

    /** The prop of the hit, or null without one. */
    public EmoteProp prop() {
        return prop;
    }

    /** 0 to 1, eased; 0 without a hit. */
    public float weight(float partialTicks) {
        if (animation == null) {
            return 0f;
        }
        float in = Math.min(1f, (ticks + (stopping ? 0f : partialTicks)) / BLEND_IN_TICKS);
        float out = stopping ? 1f - Math.min(1f, (stopTicks + partialTicks) / BLEND_OUT_TICKS) : 1f;
        float weight = Math.min(in, out);
        return weight * weight * (3f - 2f * weight);
    }

    /** The animation frame shown this frame, frozen while blending out. */
    public float pose(float partialTicks) {
        return session.pose(ticks + (stopping ? 0f : partialTicks));
    }

    /**
     * The hit's pose into {@code out}: crouching lifts the head and arm with the body, and a cough nods the head.
     * Only while {@link #weight} is above 0.
     */
    public void sample(float partialTicks, boolean crouching, float cough, EmoteSample out) {
        float pose = pose(partialTicks);
        int frame = (int) Math.floor(pose);
        animation.sample(frame, pose - frame, out.values);
        if (crouching) {
            out.values[ModelPose.HEAD * EmoteAnimation.AXES + ModelPose.Y] += 4.2f;
            out.values[ModelPose.RIGHT_ARM * EmoteAnimation.AXES + ModelPose.Y] += 4.2f;
        }
        out.values[ModelPose.HEAD * EmoteAnimation.AXES + ModelPose.X_ROT] += 0.5f * cough;
    }

    /** Only a coughing nod: the head's vanilla pitch (radians) plus the cough, everything else left alone. */
    public static void coughSample(float headPitch, float cough, EmoteSample out) {
        Arrays.fill(out.values, Float.NaN);
        out.values[ModelPose.HEAD * EmoteAnimation.AXES + ModelPose.X_ROT] = headPitch + 0.5f * cough;
    }

    /** The smoke session of the hit, or null without one. */
    public Smoke.Session session() {
        return session;
    }

    /** Ticks since the hit started, counting on through the blend-out, for the smoke. */
    public float smokeAge(float partialTicks) {
        return ticks + (stopping ? stopTicks : 0) + partialTicks;
    }

    /** Puffs are emitted until the hit starts blending out. */
    public int lastEmission() {
        return stopping ? ticks : Integer.MAX_VALUE;
    }

    public boolean isStopping() {
        return stopping;
    }

    /** How far a first-person prop has gone away while the hit blends out before its end, 0 to 1. */
    public float exit(float partialTicks) {
        return stopping && session.pose(ticks) <= 58f ? Math.min(1f, (stopTicks + partialTicks) / BLEND_OUT_TICKS)
                : 0f;
    }

    public int ticks() {
        return ticks;
    }
}
