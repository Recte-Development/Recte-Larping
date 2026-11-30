package cc.recte.module.impl.anim;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.function.DoubleSupplier;

/**
 * Plays one emote at a time on the local player. It blends in over 3 ticks and out over 4, and stops when the
 * player moves, jumps, sneaks, takes damage, attacks, uses an item or changes pose. An emote from the wheel can
 * switch the camera to third person for the dance and back (to the front view when it brings a prop, so the prop
 * shows), and start its song.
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
    /** The camera mode the emote switched to and the one to go back to; -1 when it did not switch. */
    private int switchedCamera = -1;
    private int cameraBefore;

    /** Starts an emote picked from the wheel, replacing any that plays. False without a player. */
    public boolean play(EmoteCatalog.Emote emote, EmoteAnimation animation, EmoteHost host, boolean thirdPerson,
                        DoubleSupplier musicVolume) {
        restoreCamera(host);
        if (!start(emote, animation, false, host)) {
            return false;
        }
        host.stopMusic();
        if (musicVolume.getAsDouble() > 0 && !host.playMusic(emote.music(), musicVolume)) {
            LOGGER.info("No music for {}: add recte:{} with an emote music resource pack", emote.name(), emote.music());
        }
        int camera = host.cameraMode();
        int wanted = emote.prop() != null ? EmoteHost.THIRD_PERSON_FRONT : EmoteHost.THIRD_PERSON_BACK;
        if (thirdPerson && camera != wanted && (camera == EmoteHost.FIRST_PERSON || emote.prop() != null)) {
            cameraBefore = camera;
            switchedCamera = wanted;
            host.setCameraMode(wanted);
        }
        return true;
    }

    /** Starts a looping emote for standing still, with no song and no camera change. */
    public boolean startIdle(EmoteCatalog.Emote emote, EmoteAnimation animation, EmoteHost host) {
        return start(emote, animation, true, host);
    }

    private boolean start(EmoteCatalog.Emote emote, EmoteAnimation animation, boolean idle, EmoteHost host) {
        Object player = host.player();
        if (player == null) {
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

    /** Blends the emote out; the song fades and the camera goes back at once. */
    public void stop(String reason, EmoteHost host) {
        if (animation == null || stopping) {
            return;
        }
        LOGGER.debug("Stopped {} after {} ticks: {}", emote.name(), ticks, reason);
        stopping = true;
        stopTicks = 0;
        host.fadeOutMusic();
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
        if (switchedCamera >= 0 && host.cameraMode() == switchedCamera) {
            host.setCameraMode(cameraBefore);
        }
        switchedCamera = -1;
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

    /** The playing emote's prop, or null. */
    public EmoteProp prop() {
        return emote == null ? null : emote.prop();
    }

    /** See {@link EmoteAnimation#loopProgress}; frozen while blending out. */
    public float cycle(float partialTicks) {
        return animation.loopProgress(ticks, stopping ? 0f : partialTicks);
    }

    /** Ticks since the emote started, frozen while blending out. */
    public float age(float partialTicks) {
        return ticks + (stopping ? 0f : partialTicks);
    }

    /** Ticks since the emote began blending out, or 0. */
    public float stopAge(float partialTicks) {
        return stopping ? stopTicks + partialTicks : 0f;
    }

    /** 1, easing to 0 over the blend-out; world props shrink with it, as they have their own way in. */
    public float fade(float partialTicks) {
        if (!stopping) {
            return 1f;
        }
        float out = Math.min(1f, (stopTicks + partialTicks) / BLEND_OUT_TICKS);
        return 1f - out * out * (3f - 2f * out);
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
