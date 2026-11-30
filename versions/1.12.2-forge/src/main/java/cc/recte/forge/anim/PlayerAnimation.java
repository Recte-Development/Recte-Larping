package cc.recte.forge.anim;

import cc.recte.Recte;
import cc.recte.module.impl.Emotes;
import cc.recte.module.impl.WalkStyle;
import cc.recte.module.impl.Yart;
import cc.recte.module.impl.anim.EmoteProp;
import cc.recte.module.impl.anim.EmoteSample;
import cc.recte.module.impl.anim.ModelPose;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;

/**
 * The local player's emote or walk style while the player renderer draws them. Chosen once per render, it turns
 * the whole body after the body's rotation and poses every biped model drawn for the player, so armor follows.
 */
public final class PlayerAnimation {
    private static final EmoteSample SAMPLE = new EmoteSample();
    private static final ModelPose POSE = new ModelPose();
    private static final float[] BENDS = new float[ModelPose.LIMBS];
    private static final float DEGREES = (float) (180 / Math.PI);

    /** The player being drawn while they emote or walk with a style; null otherwise. */
    private static AbstractClientPlayer animated;
    private static float emoteWeight;
    private static EmoteProp prop;
    private static float cycle;
    private static boolean faced;
    private static float bodyYaw;
    private static float previousBodyYaw;
    private static float headYaw;
    private static float previousHeadYaw;
    private static float pitch;
    private static float previousPitch;

    private PlayerAnimation() {
    }

    public static void begin(AbstractClientPlayer player, float partialTicks) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (player != minecraft.player) {
            return;
        }
        Emotes emotes = Recte.modules().get(Emotes.class);
        emoteWeight = emotes.weight(partialTicks);
        prop = null;
        cycle = 0f;
        boolean walks = false;
        if (emoteWeight > 0f) {
            emotes.sample(partialTicks, SAMPLE);
            prop = emotes.prop();
            cycle = emotes.cycle(partialTicks);
            // A screen's own player preview, such as the inventory's, keeps the pose it gave the player.
            GuiScreen screen = minecraft.currentScreen;
            if (screen == null || screen instanceof GuiChat || emotes.isWheelOpen()) {
                face(player, emotes.startYaw(), emotes.startYaw(), 0f);
            }
        } else {
            emoteWeight = sampleYart(player, partialTicks);
            walks = emoteWeight <= 0f && Recte.modules().get(WalkStyle.class).isEnabled()
                    && minecraft.gameSettings.thirdPersonView != 0 && !player.isRiding() && !player.isElytraFlying();
        }
        animated = emoteWeight > 0f || walks ? player : null;
    }

    /**
     * A Yart hit, or a cough nodding the head, while no emote plays. The body turns to where the head looks, as the
     * hit's head yaw replaces the head's own turn. Sneaking already lowers the whole model here, so the hit's head
     * and arm stay where it puts them.
     */
    private static float sampleYart(AbstractClientPlayer player, float partialTicks) {
        Yart yart = Recte.modules().get(Yart.class);
        float weight = yart.weight(partialTicks);
        float pitch = player.prevRotationPitch + (player.rotationPitch - player.prevRotationPitch) * partialTicks;
        if (weight <= 0f || !yart.sample(partialTicks, false, (float) Math.toRadians(pitch),
                !player.isPlayerSleeping() && !player.isElytraFlying(), SAMPLE)) {
            return 0f;
        }
        prop = yart.hitProp();
        if (prop != null) {
            cycle = yart.pose(partialTicks);
            float body = interpolate(player.prevRenderYawOffset, player.renderYawOffset, partialTicks);
            float head = interpolate(player.prevRotationYawHead, player.rotationYawHead, partialTicks);
            face(player, body + weight * MathHelper.wrapDegrees(head - body), head, pitch);
        }
        return weight;
    }

    private static float interpolate(float previous, float current, float partialTicks) {
        return previous + MathHelper.wrapDegrees(current - previous) * partialTicks;
    }

    /** The prop the local player's emote or hit shows this render, or null. */
    public static EmoteProp prop(Entity entity) {
        return entity == animated && emoteWeight > 0f ? prop : null;
    }

    /** Times the prop: the emote's loop progress or the hit's animation frame. */
    public static float cycle() {
        return cycle;
    }

    public static float weight() {
        return emoteWeight;
    }

    public static EmoteSample sample() {
        return SAMPLE;
    }

    /** Points the body, head and pitch for this render only. */
    private static void face(AbstractClientPlayer player, float body, float head, float look) {
        bodyYaw = player.renderYawOffset;
        previousBodyYaw = player.prevRenderYawOffset;
        headYaw = player.rotationYawHead;
        previousHeadYaw = player.prevRotationYawHead;
        pitch = player.rotationPitch;
        previousPitch = player.prevRotationPitch;
        player.renderYawOffset = player.prevRenderYawOffset = body;
        player.rotationYawHead = player.prevRotationYawHead = head;
        player.rotationPitch = player.prevRotationPitch = look;
        faced = true;
    }

    public static void end(AbstractClientPlayer player) {
        if (faced && player == animated) {
            player.renderYawOffset = bodyYaw;
            player.prevRenderYawOffset = previousBodyYaw;
            player.rotationYawHead = headYaw;
            player.prevRotationYawHead = previousHeadYaw;
            player.rotationPitch = pitch;
            player.prevRotationPitch = previousPitch;
            faced = false;
        }
        if (player == animated) {
            animated = null;
        }
    }

    /** Right after the body's rotation, before the model is flipped and scaled. */
    public static void moveWholeBody(AbstractClientPlayer player) {
        if (player != animated || emoteWeight <= 0f) {
            return;
        }
        float weight = emoteWeight;
        GlStateManager.translate(SAMPLE.wholeBody(ModelPose.X, weight),
                SAMPLE.wholeBody(ModelPose.Y, weight) + EmoteSample.WHOLE_BODY_PIVOT,
                SAMPLE.wholeBody(ModelPose.Z, weight));
        GlStateManager.rotate(SAMPLE.wholeBody(ModelPose.Z_ROT, weight) * DEGREES, 0f, 0f, 1f);
        GlStateManager.rotate(SAMPLE.wholeBody(ModelPose.Y_ROT, weight) * DEGREES, 0f, 1f, 0f);
        GlStateManager.rotate(SAMPLE.wholeBody(ModelPose.X_ROT, weight) * DEGREES, 1f, 0f, 0f);
        GlStateManager.translate(0f, -EmoteSample.WHOLE_BODY_PIVOT, 0f);
    }

    /** At the end of a biped model's pose: the emote or walk style over vanilla's, then the bends. */
    public static void pose(ModelBiped model, Entity entity, float limbSwing, float limbSwingAmount) {
        if (entity != animated) {
            return;
        }
        ModelAnimation animation = ((AnimatedModel) model).recte$anim$animation();
        POSE.copyFrom(animation.remember());
        boolean bent;
        if (emoteWeight > 0f) {
            SAMPLE.applyTo(POSE, emoteWeight);
            bent = SAMPLE.bends(emoteWeight, BENDS);
        } else {
            bent = Recte.modules().get(WalkStyle.class).pose(POSE, limbSwing, limbSwingAmount, BENDS);
        }
        ModelAnimation.write(POSE, model);
        // Vanilla copied the head to the hat layer before this.
        ModelBase.copyModelAngles(model.bipedHead, model.bipedHeadwear);
        if (bent) {
            animation.bend(BENDS);
        }
    }
}
