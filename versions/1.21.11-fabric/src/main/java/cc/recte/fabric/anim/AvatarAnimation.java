package cc.recte.fabric.anim;

import cc.recte.Recte;
import cc.recte.module.impl.Emotes;
import cc.recte.module.impl.WalkStyle;
import cc.recte.module.impl.Yart;
import cc.recte.module.impl.anim.EmoteProp;
import cc.recte.module.impl.anim.EmoteSample;
import cc.recte.module.impl.anim.ModelPose;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Pose;

/**
 * The local player's emote and walk style on the player renderer: chosen per render state at extraction, then
 * applied to the whole body after its rotation and to every humanoid model posed from that state, so armor and
 * the cape follow.
 */
public final class AvatarAnimation {
    private static final ModelPose POSE = new ModelPose();
    private static final float[] BENDS = new float[ModelPose.LIMBS];

    private AvatarAnimation() {
    }

    public static void extract(Avatar avatar, AvatarRenderState state, float partialTick) {
        AnimatedAvatar animated = (AnimatedAvatar) state;
        Minecraft minecraft = Minecraft.getInstance();
        boolean self = avatar == minecraft.player;
        Emotes emotes = Recte.modules().get(Emotes.class);
        float weight = self ? emotes.weight(partialTick) : 0f;
        animated.recte$anim$setProp(null, 0f);
        if (weight > 0f) {
            emotes.sample(partialTick, animated.recte$anim$emoteSample());
            animated.recte$anim$setProp(emotes.prop(), emotes.cycle(partialTick));
            // A screen's own player preview, such as the inventory's, keeps the pose it gave the player.
            Screen screen = minecraft.screen;
            if (screen == null || screen instanceof ChatScreen || emotes.isWheelOpen()) {
                state.bodyRot = emotes.startYaw();
                state.yRot = 0f;
                state.xRot = 0f;
            }
        } else if (self) {
            weight = sampleYart(state, animated, partialTick);
        }
        animated.recte$anim$setEmoteWeight(weight);
        WalkStyle walk = Recte.modules().get(WalkStyle.class);
        animated.recte$anim$setWalks(self && weight <= 0f && walk.isEnabled()
                && !minecraft.options.getCameraType().isFirstPerson()
                && !state.isPassenger && !state.isFallFlying && !state.isVisuallySwimming);
    }

    /**
     * A Yart hit, or a cough nodding the head, while no emote plays. The body turns to where the head looks, as the
     * hit's head yaw replaces the head's own turn.
     */
    private static float sampleYart(AvatarRenderState state, AnimatedAvatar animated, float partialTick) {
        Yart yart = Recte.modules().get(Yart.class);
        float weight = yart.weight(partialTick);
        boolean canNod = !state.hasPose(Pose.SLEEPING) && !state.isVisuallySwimming && !state.isFallFlying;
        if (weight <= 0f || !yart.sample(partialTick, state.isCrouching, (float) Math.toRadians(state.xRot), canNod,
                animated.recte$anim$emoteSample())) {
            return 0f;
        }
        EmoteProp prop = yart.hitProp();
        if (prop != null) {
            animated.recte$anim$setProp(prop, yart.pose(partialTick));
            state.bodyRot += weight * state.yRot;
        }
        return weight;
    }

    /** Right after the body's rotation, before the model is flipped and scaled. */
    public static void moveWholeBody(AvatarRenderState state, PoseStack poseStack) {
        AnimatedAvatar animated = (AnimatedAvatar) state;
        float weight = animated.recte$anim$emoteWeight();
        if (weight <= 0f) {
            return;
        }
        EmoteSample sample = animated.recte$anim$emoteSample();
        poseStack.translate(sample.wholeBody(ModelPose.X, weight),
                sample.wholeBody(ModelPose.Y, weight) + EmoteSample.WHOLE_BODY_PIVOT,
                sample.wholeBody(ModelPose.Z, weight));
        poseStack.mulPose(Axis.ZP.rotation(sample.wholeBody(ModelPose.Z_ROT, weight)));
        poseStack.mulPose(Axis.YP.rotation(sample.wholeBody(ModelPose.Y_ROT, weight)));
        poseStack.mulPose(Axis.XP.rotation(sample.wholeBody(ModelPose.X_ROT, weight)));
        poseStack.translate(0f, -EmoteSample.WHOLE_BODY_PIVOT, 0f);
    }

    /** At the end of setupAnim: the emote or walk style over vanilla's pose, then the bends on player models. */
    public static void pose(HumanoidModel<?> model, HumanoidRenderState state) {
        if (!(state instanceof AnimatedAvatar animated)) {
            return;
        }
        float weight = animated.recte$anim$emoteWeight();
        if (weight <= 0f && !animated.recte$anim$walks()) {
            return;
        }
        read(ModelPose.HEAD, model.head);
        read(ModelPose.BODY, model.body);
        read(ModelPose.RIGHT_ARM, model.rightArm);
        read(ModelPose.LEFT_ARM, model.leftArm);
        read(ModelPose.RIGHT_LEG, model.rightLeg);
        read(ModelPose.LEFT_LEG, model.leftLeg);
        boolean bent;
        if (weight > 0f) {
            EmoteSample sample = animated.recte$anim$emoteSample();
            sample.applyTo(POSE, weight);
            bent = sample.bends(weight, BENDS);
        } else {
            bent = Recte.modules().get(WalkStyle.class)
                    .pose(POSE, state.walkAnimationPos, state.walkAnimationSpeed, BENDS);
        }
        write(ModelPose.HEAD, model.head);
        write(ModelPose.BODY, model.body);
        write(ModelPose.RIGHT_ARM, model.rightArm);
        write(ModelPose.LEFT_ARM, model.leftArm);
        write(ModelPose.RIGHT_LEG, model.rightLeg);
        write(ModelPose.LEFT_LEG, model.leftLeg);
        if (bent && model instanceof RiggedModel rigged) {
            rigged.recte$anim$bend(BENDS);
        }
    }

    private static void read(int part, ModelPart modelPart) {
        POSE.read(part, modelPart.x, modelPart.y, modelPart.z, modelPart.xRot, modelPart.yRot, modelPart.zRot);
    }

    private static void write(int part, ModelPart modelPart) {
        modelPart.x = POSE.get(part, ModelPose.X);
        modelPart.y = POSE.get(part, ModelPose.Y);
        modelPart.z = POSE.get(part, ModelPose.Z);
        modelPart.xRot = POSE.get(part, ModelPose.X_ROT);
        modelPart.yRot = POSE.get(part, ModelPose.Y_ROT);
        modelPart.zRot = POSE.get(part, ModelPose.Z_ROT);
    }
}
