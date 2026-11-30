package cc.recte.fabric.anim;

import cc.recte.Recte;
import cc.recte.module.impl.anim.EmoteHost;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Input;

import java.util.function.DoubleSupplier;

/** The emote modules' view of the local player and the client. */
public final class LocalEmoteHost implements EmoteHost {
    public static final LocalEmoteHost INSTANCE = new LocalEmoteHost();

    private EmoteMusic music;

    private LocalEmoteHost() {
    }

    private static LocalPlayer local() {
        return Minecraft.getInstance().player;
    }

    private static Input keys() {
        return local().input.keyPresses;
    }

    @Override
    public Object player() {
        return Minecraft.getInstance().player;
    }

    @Override
    public Object world() {
        return Minecraft.getInstance().level;
    }

    @Override
    public boolean isAlive() {
        return local().isAlive();
    }

    @Override
    public float yaw() {
        return local().getYRot();
    }

    @Override
    public int hurtTime() {
        return local().hurtTime;
    }

    @Override
    public boolean movementPressed() {
        Input keys = keys();
        return keys.forward() || keys.backward() || keys.left() || keys.right();
    }

    @Override
    public boolean jumpPressed() {
        return keys().jump();
    }

    @Override
    public boolean sneakPressed() {
        return keys().shift();
    }

    @Override
    public boolean swinging() {
        return local().swinging;
    }

    @Override
    public boolean usingItem() {
        return local().isUsingItem();
    }

    @Override
    public boolean riding() {
        return local().isPassenger();
    }

    @Override
    public boolean fallFlying() {
        return local().isFallFlying();
    }

    @Override
    public boolean swimming() {
        return local().isSwimming();
    }

    @Override
    public boolean sleeping() {
        return local().isSleeping();
    }

    @Override
    public boolean flying() {
        return local().getAbilities().flying;
    }

    @Override
    public boolean spectator() {
        return local().isSpectator();
    }

    @Override
    public boolean onGround() {
        return local().onGround();
    }

    @Override
    public double horizontalSpeedSquared() {
        return local().getDeltaMovement().horizontalDistanceSqr();
    }

    @Override
    public int cameraMode() {
        return switch (Minecraft.getInstance().options.getCameraType()) {
            case FIRST_PERSON -> EmoteHost.FIRST_PERSON;
            case THIRD_PERSON_BACK -> EmoteHost.THIRD_PERSON_BACK;
            case THIRD_PERSON_FRONT -> EmoteHost.THIRD_PERSON_FRONT;
        };
    }

    @Override
    public void setCameraMode(int mode) {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.options.setCameraType(switch (mode) {
            case EmoteHost.THIRD_PERSON_BACK -> CameraType.THIRD_PERSON_BACK;
            case EmoteHost.THIRD_PERSON_FRONT -> CameraType.THIRD_PERSON_FRONT;
            default -> CameraType.FIRST_PERSON;
        });
        // As the perspective key does, so the world is culled for the new camera.
        minecraft.levelRenderer.needsUpdate();
    }

    @Override
    public boolean playMusic(String sound, DoubleSupplier volume) {
        Identifier id = Identifier.fromNamespaceAndPath(Recte.MOD_ID, sound);
        SoundManager sounds = Minecraft.getInstance().getSoundManager();
        if (sounds.getSoundEvent(id) == null) {
            return false;
        }
        music = new EmoteMusic(SoundEvent.createVariableRangeEvent(id), volume);
        sounds.play(music);
        return true;
    }

    @Override
    public void stopMusic() {
        if (music != null) {
            Minecraft.getInstance().getSoundManager().stop(music);
            music = null;
        }
    }

    @Override
    public void fadeOutMusic() {
        if (music != null) {
            music.fadeOut();
        }
    }

    @Override
    public boolean usingMainHand() {
        return local().isUsingItem() && local().getUsedItemHand() == InteractionHand.MAIN_HAND;
    }

    @Override
    public boolean crouching() {
        return local().isCrouching();
    }

    @Override
    public float headYaw() {
        return local().getYHeadRot();
    }

    @Override
    public float scale() {
        return local().getScale();
    }

    @Override
    public double x() {
        return local().getX();
    }

    @Override
    public double y() {
        return local().getY();
    }

    @Override
    public double z() {
        return local().getZ();
    }

    @Override
    public double motionX() {
        return local().getDeltaMovement().x;
    }

    @Override
    public double motionY() {
        return local().getDeltaMovement().y;
    }

    @Override
    public double motionZ() {
        return local().getDeltaMovement().z;
    }

    @Override
    public boolean canAct() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.screen == null && minecraft.getOverlay() == null && minecraft.isWindowActive();
    }
}
