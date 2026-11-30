package cc.recte.module.impl.anim;

import java.util.function.DoubleSupplier;

/**
 * The local player and the client as emotes see them. Versions implement it over the game and hand it to
 * {@link cc.recte.module.impl.Emotes#tick}, {@link cc.recte.module.impl.IdleEmote#tick} and
 * {@link cc.recte.module.impl.Yart#tick} every client tick. The player's state, from {@link #isAlive} to
 * {@link #motionZ}, is only asked while {@link #player} is not null; the camera, music and {@link #canAct} also
 * outside a world.
 */
public interface EmoteHost {
    int FIRST_PERSON = 0;
    int THIRD_PERSON_BACK = 1;
    int THIRD_PERSON_FRONT = 2;

    /** The local player, only compared by identity; null outside a world. */
    Object player();

    /** The world the local player is in, only compared by identity. */
    Object world();

    boolean isAlive();

    /** Where the player looks, in degrees. */
    float yaw();

    /** Ticks left of the red hurt flash, which restarts high whenever the player takes damage. */
    int hurtTime();

    /** Forward, back, left or right is held. */
    boolean movementPressed();

    boolean jumpPressed();

    boolean sneakPressed();

    /** The arm is mid-swing from an attack or a use. */
    boolean swinging();

    boolean usingItem();

    boolean riding();

    /** Gliding with an elytra; always false on versions without them. */
    boolean fallFlying();

    /** In the swimming pose; always false on versions without it. */
    boolean swimming();

    boolean sleeping();

    boolean flying();

    boolean spectator();

    boolean onGround();

    /** Horizontal velocity squared, in blocks per tick. */
    double horizontalSpeedSquared();

    /** Using an item held in the main hand; on versions without an off hand, any use. */
    boolean usingMainHand();

    /** Shown crouching, which lowers the model. */
    boolean crouching();

    /** The head's yaw in degrees, which a player's body follows. */
    float headYaw();

    /** The model's scale, 1 on versions without player scaling. */
    float scale();

    double x();

    double y();

    double z();

    /** Velocity in blocks per tick. */
    double motionX();

    double motionY();

    double motionZ();

    /** No screen covers the game and its window has focus, so keys are meant for it. */
    boolean canAct();

    /** {@link #FIRST_PERSON}, {@link #THIRD_PERSON_BACK} or {@link #THIRD_PERSON_FRONT}. */
    int cameraMode();

    void setCameraMode(int mode);

    /**
     * Starts the song for an emote, sound event {@code recte:<sound>} played on a loop at a volume read every
     * tick. Returns false if no resource pack provides that sound.
     */
    boolean playMusic(String sound, DoubleSupplier volume);

    /** Stops the song started by {@link #playMusic} at once, if one plays. */
    void stopMusic();

    /** Fades the song out over 4 ticks (80, 60, 40 and 20% of its volume), then stops it. */
    void fadeOutMusic();
}
