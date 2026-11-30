package cc.recte.forge.anim;

import cc.recte.Recte;
import cc.recte.module.impl.anim.EmoteHost;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.SoundHandler;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.util.EnumHand;
import net.minecraft.util.MovementInput;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;

import java.util.function.DoubleSupplier;

/** The emote modules' view of the local player and the client. */
public final class LocalEmoteHost implements EmoteHost {
    public static final LocalEmoteHost INSTANCE = new LocalEmoteHost();

    private EmoteMusic music;

    private LocalEmoteHost() {
    }

    private static EntityPlayerSP local() {
        return Minecraft.getMinecraft().player;
    }

    @Override
    public Object player() {
        return Minecraft.getMinecraft().player;
    }

    @Override
    public Object world() {
        return Minecraft.getMinecraft().world;
    }

    @Override
    public boolean isAlive() {
        return local().isEntityAlive();
    }

    @Override
    public float yaw() {
        return local().rotationYaw;
    }

    @Override
    public int hurtTime() {
        return local().hurtTime;
    }

    @Override
    public boolean movementPressed() {
        MovementInput input = local().movementInput;
        return input.forwardKeyDown || input.backKeyDown || input.leftKeyDown || input.rightKeyDown;
    }

    @Override
    public boolean jumpPressed() {
        return local().movementInput.jump;
    }

    @Override
    public boolean sneakPressed() {
        return local().movementInput.sneak;
    }

    @Override
    public boolean swinging() {
        return local().isSwingInProgress;
    }

    @Override
    public boolean usingItem() {
        return local().isHandActive();
    }

    @Override
    public boolean riding() {
        return local().isRiding();
    }

    @Override
    public boolean fallFlying() {
        return local().isElytraFlying();
    }

    @Override
    public boolean swimming() {
        return false;
    }

    @Override
    public boolean sleeping() {
        return local().isPlayerSleeping();
    }

    @Override
    public boolean flying() {
        return local().capabilities.isFlying;
    }

    @Override
    public boolean spectator() {
        return local().isSpectator();
    }

    @Override
    public boolean onGround() {
        return local().onGround;
    }

    @Override
    public double horizontalSpeedSquared() {
        EntityPlayerSP player = local();
        return player.motionX * player.motionX + player.motionZ * player.motionZ;
    }

    /** Vanilla's third person view setting uses the same numbers. */
    @Override
    public int cameraMode() {
        return Minecraft.getMinecraft().gameSettings.thirdPersonView;
    }

    /** As the perspective key does it. */
    @Override
    public void setCameraMode(int mode) {
        Minecraft minecraft = Minecraft.getMinecraft();
        minecraft.gameSettings.thirdPersonView = mode;
        if (mode == FIRST_PERSON) {
            minecraft.entityRenderer.loadEntityShader(minecraft.getRenderViewEntity());
        } else if (mode == THIRD_PERSON_BACK) {
            minecraft.entityRenderer.loadEntityShader(null);
        }
        minecraft.renderGlobal.setDisplayListEntitiesDirty();
    }

    @Override
    public boolean playMusic(String sound, DoubleSupplier volume) {
        ResourceLocation id = new ResourceLocation(Recte.MOD_ID, sound);
        SoundHandler sounds = Minecraft.getMinecraft().getSoundHandler();
        if (sounds.getAccessor(id) == null) {
            return false;
        }
        music = new EmoteMusic(new SoundEvent(id), volume);
        sounds.playSound(music);
        return true;
    }

    @Override
    public void stopMusic() {
        if (music != null) {
            Minecraft.getMinecraft().getSoundHandler().stopSound(music);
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
        return local().isHandActive() && local().getActiveHand() == EnumHand.MAIN_HAND;
    }

    @Override
    public boolean crouching() {
        return local().isSneaking();
    }

    @Override
    public float headYaw() {
        return local().rotationYawHead;
    }

    @Override
    public float scale() {
        return 1f;
    }

    @Override
    public double x() {
        return local().posX;
    }

    @Override
    public double y() {
        return local().posY;
    }

    @Override
    public double z() {
        return local().posZ;
    }

    @Override
    public double motionX() {
        return local().motionX;
    }

    @Override
    public double motionY() {
        return local().motionY;
    }

    @Override
    public double motionZ() {
        return local().motionZ;
    }

    @Override
    public boolean canAct() {
        Minecraft minecraft = Minecraft.getMinecraft();
        return minecraft.currentScreen == null && minecraft.inGameHasFocus;
    }
}
