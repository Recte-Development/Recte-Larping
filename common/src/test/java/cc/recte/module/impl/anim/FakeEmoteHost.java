package cc.recte.module.impl.anim;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleSupplier;

/** A local player standing still on the ground, in first person, whose state tests change field by field. */
public final class FakeEmoteHost implements EmoteHost {
    public Object player = new Object();
    public Object world = new Object();
    public boolean alive = true;
    public float yaw;
    public int hurtTime;
    public boolean movement;
    public boolean jump;
    public boolean sneak;
    public boolean swinging;
    public boolean usingItem;
    public boolean riding;
    public boolean fallFlying;
    public boolean swimming;
    public boolean sleeping;
    public boolean flying;
    public boolean spectator;
    public boolean onGround = true;
    public double horizontalSpeedSquared;
    public boolean usingMainHand;
    public boolean crouching;
    public double x;
    public double y;
    public double z;
    public double motionX;
    public boolean canAct = true;
    public int camera = FIRST_PERSON;
    /** Whether a resource pack provides emote songs. */
    public boolean hasMusic = true;
    public final List<String> songs = new ArrayList<String>();
    public boolean musicPlaying;
    public boolean musicFading;

    @Override
    public Object player() {
        return player;
    }

    @Override
    public Object world() {
        return world;
    }

    @Override
    public boolean isAlive() {
        return alive;
    }

    @Override
    public float yaw() {
        return yaw;
    }

    @Override
    public int hurtTime() {
        return hurtTime;
    }

    @Override
    public boolean movementPressed() {
        return movement;
    }

    @Override
    public boolean jumpPressed() {
        return jump;
    }

    @Override
    public boolean sneakPressed() {
        return sneak;
    }

    @Override
    public boolean swinging() {
        return swinging;
    }

    @Override
    public boolean usingItem() {
        return usingItem;
    }

    @Override
    public boolean riding() {
        return riding;
    }

    @Override
    public boolean fallFlying() {
        return fallFlying;
    }

    @Override
    public boolean swimming() {
        return swimming;
    }

    @Override
    public boolean sleeping() {
        return sleeping;
    }

    @Override
    public boolean flying() {
        return flying;
    }

    @Override
    public boolean spectator() {
        return spectator;
    }

    @Override
    public boolean onGround() {
        return onGround;
    }

    @Override
    public double horizontalSpeedSquared() {
        return horizontalSpeedSquared;
    }

    @Override
    public int cameraMode() {
        return camera;
    }

    @Override
    public void setCameraMode(int mode) {
        camera = mode;
    }

    @Override
    public boolean playMusic(String sound, DoubleSupplier volume) {
        if (!hasMusic) {
            return false;
        }
        songs.add(sound);
        musicPlaying = true;
        return true;
    }

    @Override
    public void stopMusic() {
        musicPlaying = false;
        musicFading = false;
    }

    @Override
    public void fadeOutMusic() {
        musicFading = musicPlaying;
    }

    @Override
    public boolean usingMainHand() {
        return usingMainHand;
    }

    @Override
    public boolean crouching() {
        return crouching;
    }

    @Override
    public float headYaw() {
        return yaw;
    }

    @Override
    public float scale() {
        return 1f;
    }

    @Override
    public double x() {
        return x;
    }

    @Override
    public double y() {
        return y;
    }

    @Override
    public double z() {
        return z;
    }

    @Override
    public double motionX() {
        return motionX;
    }

    @Override
    public double motionY() {
        return 0;
    }

    @Override
    public double motionZ() {
        return 0;
    }

    @Override
    public boolean canAct() {
        return canAct;
    }
}
