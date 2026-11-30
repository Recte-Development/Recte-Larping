package cc.recte.fabric.anim;

import cc.recte.Recte;
import cc.recte.module.impl.Yart;
import cc.recte.module.impl.anim.CashFan;
import cc.recte.module.impl.anim.CryptoRock;
import cc.recte.module.impl.anim.EmoteAnimation;
import cc.recte.module.impl.anim.EmoteProp;
import cc.recte.module.impl.anim.EmoteSample;
import cc.recte.module.impl.anim.ModelPose;
import cc.recte.module.impl.anim.PropModels;
import cc.recte.module.impl.anim.PropPose;
import cc.recte.module.impl.anim.Rifle;
import cc.recte.module.impl.anim.YartProps;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Props held by the local player's model: the cash fans, the rifle and the pickaxe in place of both hands' items,
 * and Yart's yart or vape in the right hand; also the hit prop held up to the first-person view.
 */
public final class PropHands {
    private static final int FULL_BRIGHT = 0xF000F0;
    private static final int WHITE = 0xFFFFFFFF;

    private PropHands() {
    }

    /** From the item layer: true when a prop takes the hands, so neither held item is drawn. */
    public static boolean submit(PlayerModel model, AvatarRenderState state, PoseStack poseStack,
                                 SubmitNodeCollector collector, int light) {
        AnimatedAvatar animated = (AnimatedAvatar) state;
        float weight = animated.recte$anim$emoteWeight();
        EmoteProp prop = animated.recte$anim$prop();
        if (weight <= 0f || prop == null) {
            return false;
        }
        EmoteSample sample = animated.recte$anim$emoteSample();
        switch (prop) {
            case CASH_FANS:
                cashFans(model, state, sample, weight, animated.recte$anim$cycle(), poseStack, collector, light);
                return true;
            case AK47:
                return rifle(model, state, sample, weight, animated.recte$anim$cycle(), poseStack, collector, light);
            case CRYPTO_ROCK:
                return pickaxe(model, sample, weight, poseStack, collector, light);
            default:
                return false;
        }
    }

    private static void cashFans(PlayerModel model, AvatarRenderState state, EmoteSample sample, float weight,
                                 float cycle, PoseStack poseStack, SubmitNodeCollector collector, int light) {
        float scale = sample.prop(EmoteAnimation.PROP, EmoteAnimation.SCALE, 1f) * weight;
        if (scale < 0.001f) {
            return;
        }
        float pitch = sample.prop(EmoteAnimation.PROP, ModelPose.X_ROT, 0f);
        float yaw = sample.prop(EmoteAnimation.PROP, ModelPose.Y_ROT, 0f);
        float roll = sample.prop(EmoteAnimation.PROP, ModelPose.Z_ROT, 0f);
        float spread = sample.prop(EmoteAnimation.PROP, EmoteAnimation.SPREAD, 0f);
        RenderType type = RenderTypes.entityCutout(texture(EmoteProp.CASH_FANS.albedo()));
        for (HumanoidArm arm : HumanoidArm.values()) {
            float[] fan = CashFan.mesh(arm == HumanoidArm.RIGHT, pitch, yaw, roll, spread, scale, cycle);
            poseStack.pushPose();
            model.translateToHand(state, arm, poseStack);
            collector.submitCustomGeometry(poseStack, type, (pose, consumer) -> {
                for (int i = 0; i < fan.length; i += CashFan.STRIDE) {
                    int grey = Math.round(Math.max(0f, Math.min(1f, fan[i + 8])) * 255);
                    consumer.addVertex(pose, fan[i], fan[i + 1], fan[i + 2])
                            .setColor(0xFF000000 | grey * 0x010101)
                            .setUv(fan[i + 3], fan[i + 4])
                            .setOverlay(OverlayTexture.NO_OVERLAY)
                            .setLight(light)
                            .setNormal(pose, fan[i + 5], fan[i + 6], fan[i + 7]);
                }
            });
            poseStack.popPose();
        }
    }

    /** In the right hand while the hold channel says so, else slung across the back. */
    private static boolean rifle(PlayerModel model, AvatarRenderState state, EmoteSample sample, float weight,
                                 float cycle, PoseStack poseStack, SubmitNodeCollector collector, int light) {
        float[] mesh = PropModels.quads(EmoteProp.AK47.id());
        if (mesh == null) {
            return false;
        }
        float scale = sample.prop(EmoteAnimation.PROP, EmoteAnimation.SCALE, 1f) * weight;
        if (scale < 0.001f) {
            return true;
        }
        boolean held = sample.prop(EmoteAnimation.PROP, EmoteAnimation.HOLD, 0f) >= 0.5f;
        poseStack.pushPose();
        if (held) {
            model.translateToHand(state, HumanoidArm.RIGHT, poseStack);
        } else {
            model.root().translateAndRotate(poseStack);
            model.body.translateAndRotate(poseStack);
        }
        Rifle.place(new StackPose(poseStack), held, sample.prop(EmoteAnimation.PROP, ModelPose.X_ROT, 0f),
                sample.prop(EmoteAnimation.PROP, ModelPose.Y_ROT, 0f),
                sample.prop(EmoteAnimation.PROP, ModelPose.Z_ROT, 0f), scale);
        Identifier albedo = texture(EmoteProp.AK47.albedo());
        RenderType solid = RenderTypes.entitySolid(albedo);
        quads(collector, poseStack, solid, mesh, WHITE, light);
        if (held && weight >= 0.999f) {
            quads(collector.order(1), poseStack, RenderTypes.eyes(albedo), Rifle.muzzle(cycle), WHITE, FULL_BRIGHT);
            Vector3f down = new Matrix3f(poseStack.last().normal()).invert().transform(new Vector3f(0f, -1f, 0f));
            if (down.lengthSquared() > 1.0E-12f) {
                down.normalize();
                quads(collector, poseStack, solid, Rifle.shells(cycle, down.x, down.y, down.z), WHITE, light);
            }
        }
        poseStack.popPose();
        return true;
    }

    /** Crypto Mining's tool, placed from the model root. */
    private static boolean pickaxe(PlayerModel model, EmoteSample sample, float weight, PoseStack poseStack,
                                   SubmitNodeCollector collector, int light) {
        float[] mesh = PropModels.quads(PropModels.PICKAXE);
        if (mesh == null) {
            return false;
        }
        float scale = sample.prop(EmoteAnimation.TOOL, EmoteAnimation.SCALE, 1f) * weight;
        if (scale < 0.001f) {
            return true;
        }
        poseStack.pushPose();
        model.root().translateAndRotate(poseStack);
        CryptoRock.placeTool(new StackPose(poseStack), sample.prop(EmoteAnimation.TOOL, ModelPose.X, 0f),
                sample.prop(EmoteAnimation.TOOL, ModelPose.Y, 0f), sample.prop(EmoteAnimation.TOOL, ModelPose.Z, 0f),
                sample.prop(EmoteAnimation.TOOL, ModelPose.X_ROT, 0f),
                sample.prop(EmoteAnimation.TOOL, ModelPose.Y_ROT, 0f),
                sample.prop(EmoteAnimation.TOOL, ModelPose.Z_ROT, 0f), scale);
        quads(collector, poseStack, RenderTypes.entitySolid(texture("emotes/props/" + PropModels.PICKAXE
                + "/albedo.png")), mesh, WHITE, light);
        poseStack.popPose();
        return true;
    }

    /** From the item layer's right arm: true when Yart's prop replaces the item in that hand. */
    public static boolean submitRightArm(PlayerModel model, AvatarRenderState state, PoseStack poseStack,
                                         SubmitNodeCollector collector, int light) {
        AnimatedAvatar animated = (AnimatedAvatar) state;
        float weight = animated.recte$anim$emoteWeight();
        EmoteProp prop = animated.recte$anim$prop();
        if (weight <= 0f || prop != EmoteProp.YART && prop != EmoteProp.VAPE) {
            return false;
        }
        EmoteSample sample = animated.recte$anim$emoteSample();
        float scale = sample.prop(EmoteAnimation.PROP, EmoteAnimation.SCALE, 1f) * weight;
        if (scale < 0.001f) {
            return true;
        }
        poseStack.pushPose();
        model.translateToHand(state, HumanoidArm.RIGHT, poseStack);
        YartProps.place(prop, new StackPose(poseStack), sample.prop(EmoteAnimation.PROP, ModelPose.X_ROT, 0f),
                sample.prop(EmoteAnimation.PROP, ModelPose.Y_ROT, 0f),
                sample.prop(EmoteAnimation.PROP, ModelPose.Z_ROT, 0f), scale);
        yartProp(prop, YartProps.glow(prop, animated.recte$anim$cycle()) * weight, poseStack, collector, light);
        poseStack.popPose();
        return true;
    }

    /**
     * Wraps the first-person arm: while a hit holds its prop up, the prop is drawn in view instead of the main
     * hand; before and after, the hand's item sinks out of the way. Returns false when vanilla should draw.
     */
    public static boolean firstPerson(boolean mainHand, boolean rightHanded, float pt, PoseStack poseStack,
                                      SubmitNodeCollector collector, int light) {
        Yart yart = Recte.modules().get(Yart.class);
        EmoteProp prop = mainHand && yart.isEnabled() ? yart.hitProp() : null;
        if (prop == null) {
            return false;
        }
        float age = yart.pose(pt);
        poseStack.pushPose();
        boolean shown = YartProps.placeInView(prop, new StackPose(poseStack), age, yart.exit(pt), yart.cough(pt),
                rightHanded);
        if (shown) {
            yartProp(prop, YartProps.glow(prop, age), poseStack, collector, light);
        }
        poseStack.popPose();
        return shown;
    }

    /** The main hand item's sink while a hit or a cough plays: y and z offsets in blocks, or null for none. */
    public static float[] loweredItem(float pt) {
        Yart yart = Recte.modules().get(Yart.class);
        if (!yart.isEnabled()) {
            return null;
        }
        EmoteProp prop = yart.hitProp();
        return YartProps.lowered(prop, prop == null ? 0f : yart.pose(pt), yart.exit(pt), yart.cough(pt));
    }

    private static void yartProp(EmoteProp prop, float glow, PoseStack poseStack, SubmitNodeCollector collector,
                                 int light) {
        Identifier albedo = texture(prop.albedo());
        int glowColor = 0xFF000000 | YartProps.glowColor(prop, glow);
        if (prop == EmoteProp.YART) {
            quads(collector, poseStack, RenderTypes.entitySolid(albedo), YartProps.YART, WHITE, light);
            if (glow > 0f) {
                quads(collector.order(1), poseStack, RenderTypes.eyes(albedo), YartProps.YART_EMBER, glowColor,
                        FULL_BRIGHT);
            }
            return;
        }
        quads(collector, poseStack, RenderTypes.entitySolid(albedo), YartProps.VAPE, WHITE, light);
        quads(collector.order(1), poseStack, RenderTypes.entityTranslucent(albedo), YartProps.VAPE_TANK, WHITE, light);
        if (glow > 0f) {
            quads(collector.order(2), poseStack, RenderTypes.eyes(albedo), YartProps.VAPE_LIGHTS, glowColor,
                    FULL_BRIGHT);
        }
    }

    private static void quads(OrderedSubmitNodeCollector collector, PoseStack poseStack, RenderType type,
                              float[] quads, int argb, int light) {
        collector.submitCustomGeometry(poseStack, type, (pose, consumer) -> {
            for (int i = 0; i < quads.length; i += Rifle.STRIDE) {
                consumer.addVertex(pose, quads[i], quads[i + 1], quads[i + 2])
                        .setColor(argb)
                        .setUv(quads[i + 3], quads[i + 4])
                        .setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(light)
                        .setNormal(pose, quads[i + 5], quads[i + 6], quads[i + 7]);
            }
        });
    }

    static Identifier texture(String path) {
        return Identifier.fromNamespaceAndPath(Recte.MOD_ID, path);
    }

    /** The props' view of a pose stack. */
    private static final class StackPose implements PropPose {
        private final PoseStack stack;

        StackPose(PoseStack stack) {
            this.stack = stack;
        }

        @Override
        public void translate(float x, float y, float z) {
            stack.translate(x, y, z);
        }

        @Override
        public void rotate(float x, float y, float z, float w) {
            stack.mulPose(new Quaternionf(x, y, z, w));
        }

        @Override
        public void scale(float x, float y, float z) {
            stack.scale(x, y, z);
        }
    }
}
