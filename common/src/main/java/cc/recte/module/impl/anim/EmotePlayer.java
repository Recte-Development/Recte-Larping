package cc.recte.module.impl.anim;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.function.DoubleSupplier;

/**
 * Plays one emote at a time on the local player. It blends in over 3 ticks and out over 4, and stops when the
 * player moves, jumps, sneaks, takes damage, attacks, uses an item or changes pose. An emote from the wheel can
 * switch the camera from first to third person for the dance and back, and start its song.
 */
public final class EmotePlayer {
    private static final float BLEND_IN_TICKS = 3f;
    private static final int BLEND_OUT_TICKS = 4;
    private static final Logger LOGGER = LogManager.getLogger(EmotePlayer.class);

    private EmoteCatalog.Emote emote;
    private EmoteAnimation animation;
    private boolean idle;
    private int ticks;
    private boolean stopping;
    private int stopTicks;
    private Object player;
    private Object world;
    private int lastHurtTime;
    private float startYaw;
    private boolean cameraSwitched;

    /** Starts an emote picked from the wheel, replacing any that plays. False if it cannot load. */
    public boolean play(EmoteCatalog.Emote emote, EmoteHost host, boolean thirdPerson, DoubleSupplier musicVolume) {
        if (!start(emote, false, host)) {
            return false;
        }
        host.stopMusic();
        if (musicVolume.getAsDouble() > 0 && !host.playMusic(emote.music(), musicVolume)) {
            LOGGER.info("No music for {}: add recte:{} with an emote music resource pack", emote.name(), emote.music());
        }
        if (thirdPerson && host.cameraMode() == EmoteHost.FIRST_PERSON) {
            host.setCameraMode(EmoteHost.THIRD_PERSON_BACK);
            cameraSwitched = true;
        }
        return true;
    }

    /** Starts a looping emote for standing still, with no song and no camera change. */
    public boolean startIdle(EmoteCatalog.Emote emote, EmoteHost host) {
        return start(emote, true, host);
    }

    private boolean start(EmoteCatalog.Emote emote, boolean idle, EmoteHost host) {
        EmoteAnimation animation = emote.animation();
        Object player = host.player();
        if (animation == null || player == null) {
            return false;
        }
        this.emote = emote;
        this.animation = animation;
        this.idle = idle;
        ticks = 0;
        stopping = false;
        stopTicks = 0;
        this.player = player;
        world = host.world();
        lastHurtTime = host.hurtTime();
        startYaw = host.yaw();
        return true;
    }

    /** Blends the emote out; the song stops and the camera goes back at once. */
    public void stop(String reason, EmoteHost host) {
        if (animation == null || stopping) {
            return;
        }
        LOGGER.debug("Stopped {} after {} ticks: {}", emote.name(), ticks, reason);
        stopping = true;
        stopTicks = 0;
        host.stopMusic();
        restoreCamera(host);
    }

    /** Ends the emote without blending out. */
    public void end(String reason, EmoteHost host) {
        if (animation == null) {
            return;
        }
        if (!stopping) {
            LOGGER.debug("Stopped {} after {} ticks: {}", emote.name(), ticks, reason);
        }
        host.stopMusic();
        restoreCamera(host);
        emote = null;
        animation = null;
        idle = false;
        stopping = false;
        player = null;
        world = null;
    }

    /** The camera goes back unless the player picked another view during the emote. */
    private void restoreCamera(EmoteHost host) {
        if (cameraSwitched && host.cameraMode() == EmoteHost.THIRD_PERSON_BACK) {
            host.setCameraMode(EmoteHost.FIRST_PERSON);
        }
        cameraSwitched = false;
    }

    public void tick(EmoteHost host) {
        if (animation == null) {
            return;
        }
        Object current = host.player();
        if (current == null || current != player || host.world() != world || !host.isAlive()) {
            end("world or player changed", host);
            return;
        }
        if (stopping) {
            if (++stopTicks >= BLEND_OUT_TICKS) {
                end("blend finished", host);
            }
            return;
        }
        ticks++;
        String reason = stopReason(host);
        if (reason != null) {
            stop(reason, host);
        } else if (animation.isFinished(ticks)) {
            stop("emote finished", host);
        }
    }

    private String stopReason(EmoteHost host) {
        if (host.movementPressed()) {
            return "movement input";
        }
        if (host.jumpPressed()) {
            return "jump";
        }
        if (host.sneakPressed()) {
            return "sneak";
        }
        int hurtTime = host.hurtTime();
        boolean hurt = hurtTime > lastHurtTime;
        lastHurtTime = hurtTime;
        if (hurt) {
            return "took damage";
        }
        if (host.swinging() || host.usingItem()) {
            return "attack or item use";
        }
        if (host.riding() || host.fallFlying() || host.swimming() || host.sleeping() || host.flying()) {
            return "pose changed";
        }
        return null;
    }

    /** How strongly the emote shows, 0 to 1, eased; 0 when none plays. */
    public float weight(float partialTicks) {
        if (animation == null) {
            return 0f;
        }
        float in = Math.min(1f, (ticks + (stopping ? 0f : partialTicks)) / BLEND_IN_TICKS);
        float out = stopping ? 1f - Math.min(1f, (stopTicks + partialTicks) / BLEND_OUT_TICKS) : 1f;
        float weight = Math.min(in, out);
        return weight * weight * (3f - 2f * weight);
    }

    /** The emote's pose this frame; it holds still while blending out. Only valid while {@link #isEmoting}. */
    public void sample(float partialTicks, EmoteSample out) {
        animation.sample(ticks, stopping ? 0f : partialTicks, out.values);
    }

    /** Playing or blending out. */
    public boolean isEmoting() {
        return animation != null;
    }

    /** Playing and not blending out. */
    public boolean isPlaying() {
        return animation != null && !stopping;
    }

    public boolean isIdle() {
        return idle;
    }

    /** The emote's name while one is emoting. */
    public String name() {
        return emote == null ? "" : emote.name();
    }

    /** Where the player looked when the emote started, in degrees. */
    public float startYaw() {
        return startYaw;
    }
}
