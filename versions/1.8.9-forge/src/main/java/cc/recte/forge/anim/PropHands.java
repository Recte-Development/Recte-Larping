package cc.recte.forge.anim;

import cc.recte.Recte;
import cc.recte.forge.mixin.module.anim.FirstPersonInvoker;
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
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.vector.Matrix4f;
import org.lwjgl.util.vector.Vector4f;

import java.nio.FloatBuffer;
import java.util.HashMap;
import java.util.Map;

/**
 * Props held by the local player's model: the cash fans, the rifle and the pickaxe in place of both hands' items,
 * and Yart's yart or vape in the right hand; also the hit prop held up to the first-person view. Drawn with the
 * entity's lighting, as held items are.
 */
public final class PropHands {
    private static final Map<String, ResourceLocation> TEXTURES = new HashMap<String, ResourceLocation>();
    private static final FloatBuffer MATRIX = BufferUtils.createFloatBuffer(16);
    private static final float DEGREES = (float) (180 / Math.PI);
    private static final GlPose POSE = new GlPose();

    private PropHands() {
    }

    /** From the held-item layer: true when a prop takes the hands, so neither held item is drawn. */
    public static boolean render(ModelPlayer model, EntityLivingBase entity) {
        EmoteProp prop = PlayerAnimation.prop(entity);
        if (prop == null) {
            return false;
        }
        float weight = PlayerAnimation.weight();
        EmoteSample sample = PlayerAnimation.sample();
        switch (prop) {
            case CASH_FANS:
                cashFans(model, entity, sample, weight, PlayerAnimation.cycle());
                return true;
            case AK47:
                return rifle(model, entity, sample, weight, PlayerAnimation.cycle());
            case CRYPTO_ROCK:
                return pickaxe(entity, sample, weight);
            default:
                return false;
        }
    }

    /** Held items are lowered with the sneaking model, which the item layer does by hand. */
    private static void followSneak(EntityLivingBase entity) {
        if (entity.isSneaking()) {
            GlStateManager.translate(0f, 0.2f, 0f);
        }
    }

    private static void cashFans(ModelPlayer model, EntityLivingBase entity, EmoteSample sample, float weight,
                                 float cycle) {
        float scale = sample.prop(EmoteAnimation.PROP, EmoteAnimation.SCALE, 1f) * weight;
        if (scale < 0.001f) {
            return;
        }
        float pitch = sample.prop(EmoteAnimation.PROP, ModelPose.X_ROT, 0f);
        float yaw = sample.prop(EmoteAnimation.PROP, ModelPose.Y_ROT, 0f);
        float roll = sample.prop(EmoteAnimation.PROP, ModelPose.Z_ROT, 0f);
        float spread = sample.prop(EmoteAnimation.PROP, EmoteAnimation.SPREAD, 0f);
        bind(EmoteProp.CASH_FANS.albedo());
        for (boolean right : new boolean[]{true, false}) {
            float[] fan = CashFan.mesh(right, pitch, yaw, roll, spread, scale, cycle);
            GlStateManager.pushMatrix();
            followSneak(entity);
            if (right) {
                model.postRenderArm(0.0625f);
            } else {
                // Items only ever go in the right hand here, so the left arm has no helper of its own.
                model.bipedLeftArm.postRender(0.0625f);
                ((AnimatedModel) model).recte$anim$animation().followLeftForearm();
            }
            WorldRenderer buffer = begin();
            for (int i = 0; i < fan.length; i += CashFan.STRIDE) {
                int grey = Math.round(Math.max(0f, Math.min(1f, fan[i + 8])) * 255);
                buffer.pos(fan[i], fan[i + 1], fan[i + 2]).tex(fan[i + 3], fan[i + 4]).color(grey, grey, grey, 255)
                        .normal(fan[i + 5], fan[i + 6], fan[i + 7]).endVertex();
            }
            Tessellator.getInstance().draw();
            GlStateManager.popMatrix();
        }
    }

    /** In the right hand while the hold channel says so, else slung across the back. */
    private static boolean rifle(ModelPlayer model, EntityLivingBase entity, EmoteSample sample, float weight,
                                 float cycle) {
        float[] mesh = PropModels.quads(EmoteProp.AK47.id());
        if (mesh == null) {
            return false;
        }
        float scale = sample.prop(EmoteAnimation.PROP, EmoteAnimation.SCALE, 1f) * weight;
        if (scale < 0.001f) {
            return true;
        }
        boolean held = sample.prop(EmoteAnimation.PROP, EmoteAnimation.HOLD, 0f) >= 0.5f;
        GlStateManager.pushMatrix();
        followSneak(entity);
        if (held) {
            model.postRenderArm(0.0625f);
        } else {
            model.bipedBody.postRender(0.0625f);
        }
        Rifle.place(POSE, held, sample.prop(EmoteAnimation.PROP, ModelPose.X_ROT, 0f),
                sample.prop(EmoteAnimation.PROP, ModelPose.Y_ROT, 0f),
                sample.prop(EmoteAnimation.PROP, ModelPose.Z_ROT, 0f), scale);
        bind(EmoteProp.AK47.albedo());
        quads(mesh, 0xFFFFFFFF);
        if (held && weight >= 0.999f) {
            float[] down = localDown();
            if (down != null) {
                quads(Rifle.shells(cycle, down[0], down[1], down[2]), 0xFFFFFFFF);
            }
            glowing(Rifle.muzzle(cycle), 0xFFFFFFFF);
        }
        GlStateManager.popMatrix();
        return true;
    }

    /**
     * The world's down in the current model space, which the ejected shells fall along: the model-view holds the
     * camera's rotation too, so world down goes through that first.
     */
    private static float[] localDown() {
        MATRIX.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MATRIX);
        Matrix4f modelView = new Matrix4f();
        modelView.load(MATRIX);
        Matrix4f inverse = Matrix4f.invert(modelView, null);
        if (inverse == null) {
            return null;
        }
        Matrix4f view = PropStage.viewRotation();
        if (view == null) {
            return null;
        }
        Vector4f down = Matrix4f.transform(view, new Vector4f(0f, -1f, 0f, 0f), null);
        Vector4f local = Matrix4f.transform(inverse, down, null);
        float length = (float) Math.sqrt(local.x * local.x + local.y * local.y + local.z * local.z);
        return length < 1.0E-6f ? null : new float[]{local.x / length, local.y / length, local.z / length};
    }

    /** Crypto Mining's tool, placed from the model's origin. */
    private static boolean pickaxe(EntityLivingBase entity, EmoteSample sample, float weight) {
        float[] mesh = PropModels.quads(PropModels.PICKAXE);
        if (mesh == null) {
            return false;
        }
        float scale = sample.prop(EmoteAnimation.TOOL, EmoteAnimation.SCALE, 1f) * weight;
        if (scale < 0.001f) {
            return true;
        }
        GlStateManager.pushMatrix();
        followSneak(entity);
        CryptoRock.placeTool(POSE, sample.prop(EmoteAnimation.TOOL, ModelPose.X, 0f),
                sample.prop(EmoteAnimation.TOOL, ModelPose.Y, 0f), sample.prop(EmoteAnimation.TOOL, ModelPose.Z, 0f),
                sample.prop(EmoteAnimation.TOOL, ModelPose.X_ROT, 0f),
                sample.prop(EmoteAnimation.TOOL, ModelPose.Y_ROT, 0f),
                sample.prop(EmoteAnimation.TOOL, ModelPose.Z_ROT, 0f), scale);
        bind("emotes/props/" + PropModels.PICKAXE + "/albedo.png");
        quads(mesh, 0xFFFFFFFF);
        GlStateManager.popMatrix();
        return true;
    }

    /** From the held-item layer: true when Yart's prop replaces the right hand's item. */
    public static boolean renderRightArm(ModelPlayer model, EntityLivingBase entity) {
        EmoteProp prop = PlayerAnimation.prop(entity);
        if (prop != EmoteProp.YART && prop != EmoteProp.VAPE) {
            return false;
        }
        float weight = PlayerAnimation.weight();
        EmoteSample sample = PlayerAnimation.sample();
        float scale = sample.prop(EmoteAnimation.PROP, EmoteAnimation.SCALE, 1f) * weight;
        if (scale < 0.001f) {
            return true;
        }
        GlStateManager.pushMatrix();
        followSneak(entity);
        model.postRenderArm(0.0625f);
        YartProps.place(prop, POSE, sample.prop(EmoteAnimation.PROP, ModelPose.X_ROT, 0f),
                sample.prop(EmoteAnimation.PROP, ModelPose.Y_ROT, 0f),
                sample.prop(EmoteAnimation.PROP, ModelPose.Z_ROT, 0f), scale);
        yartProp(prop, YartProps.glow(prop, PlayerAnimation.cycle()) * weight);
        GlStateManager.popMatrix();
        return true;
    }

    /**
     * Instead of vanilla's first-person pass while a hit holds its prop up, with the same light and sway; false
     * when vanilla should draw.
     */
    public static boolean renderInView(ItemRenderer renderer, float partialTicks) {
        Yart yart = Recte.modules().get(Yart.class);
        EmoteProp prop = yart.isEnabled() ? yart.hitProp() : null;
        float age = prop == null ? 0f : yart.pose(partialTicks);
        float exit = prop == null ? 0f : yart.exit(partialTicks);
        if (prop == null || !YartProps.isInView(age, exit)) {
            return false;
        }
        EntityPlayerSP player = Minecraft.getMinecraft().thePlayer;
        FirstPersonInvoker hand = (FirstPersonInvoker) renderer;
        hand.recte$anim$rotateArroundXAndY(
                player.prevRotationPitch + (player.rotationPitch - player.prevRotationPitch) * partialTicks,
                player.prevRotationYaw + (player.rotationYaw - player.prevRotationYaw) * partialTicks);
        hand.recte$anim$setLightMapFromPlayer(player);
        hand.recte$anim$rotateWithPlayerRotations(player, partialTicks);
        GlStateManager.enableRescaleNormal();
        GlStateManager.pushMatrix();
        YartProps.placeInView(prop, POSE, age, exit, yart.cough(partialTicks), true);
        yartProp(prop, YartProps.glow(prop, age));
        GlStateManager.popMatrix();
        GlStateManager.disableRescaleNormal();
        RenderHelper.disableStandardItemLighting();
        return true;
    }

    /** The main hand item's sink while a hit or a cough plays: y and z offsets in blocks, or null for none. */
    public static float[] loweredItem(float partialTicks) {
        Yart yart = Recte.modules().get(Yart.class);
        if (!yart.isEnabled()) {
            return null;
        }
        EmoteProp prop = yart.hitProp();
        return YartProps.lowered(prop, prop == null ? 0f : yart.pose(partialTicks), yart.exit(partialTicks),
                yart.cough(partialTicks));
    }

    private static void yartProp(EmoteProp prop, float glow) {
        bind(prop.albedo());
        int glowColor = 0xFF000000 | YartProps.glowColor(prop, glow);
        if (prop == EmoteProp.YART) {
            quads(YartProps.YART, 0xFFFFFFFF);
            if (glow > 0f) {
                glowing(YartProps.YART_EMBER, glowColor);
            }
            return;
        }
        quads(YartProps.VAPE, 0xFFFFFFFF);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE,
                GL11.GL_ONE_MINUS_SRC_ALPHA);
        quads(YartProps.VAPE_TANK, 0xFFFFFFFF);
        GlStateManager.disableBlend();
        if (glow > 0f) {
            glowing(YartProps.VAPE_LIGHTS, glowColor);
        }
    }

    /** Lit like the entity, with the texture bound. */
    private static void quads(float[] quads, int argb) {
        WorldRenderer buffer = begin();
        int red = argb >> 16 & 0xFF;
        int green = argb >> 8 & 0xFF;
        int blue = argb & 0xFF;
        int alpha = argb >>> 24;
        for (int i = 0; i < quads.length; i += Rifle.STRIDE) {
            buffer.pos(quads[i], quads[i + 1], quads[i + 2]).tex(quads[i + 3], quads[i + 4])
                    .color(red, green, blue, alpha).normal(quads[i + 5], quads[i + 6], quads[i + 7]).endVertex();
        }
        Tessellator.getInstance().draw();
    }

    /** Fullbright and added onto what is behind, like glowing eyes. */
    private static void glowing(float[] quads, int argb) {
        float lastX = OpenGlHelper.lastBrightnessX;
        float lastY = OpenGlHelper.lastBrightnessY;
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240f, 240f);
        GlStateManager.disableLighting();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GL11.GL_ONE, GL11.GL_ONE);
        GlStateManager.depthMask(false);
        quads(quads, argb);
        GlStateManager.depthMask(true);
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GlStateManager.disableBlend();
        GlStateManager.enableLighting();
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lastX, lastY);
    }

    private static WorldRenderer begin() {
        WorldRenderer buffer = Tessellator.getInstance().getWorldRenderer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR_NORMAL);
        return buffer;
    }

    static void bind(String path) {
        ResourceLocation texture = TEXTURES.get(path);
        if (texture == null) {
            texture = new ResourceLocation(Recte.MOD_ID, path);
            TEXTURES.put(path, texture);
        }
        Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
    }

    /** The props' view of the GL model-view stack. */
    private static final class GlPose implements PropPose {
        @Override
        public void translate(float x, float y, float z) {
            GlStateManager.translate(x, y, z);
        }

        @Override
        public void rotate(float x, float y, float z, float w) {
            float sin = (float) Math.sqrt(x * x + y * y + z * z);
            if (sin < 1.0E-7f) {
                return;
            }
            float angle = 2f * (float) Math.atan2(sin, w) * DEGREES;
            GlStateManager.rotate(angle, x / sin, y / sin, z / sin);
        }

        @Override
        public void scale(float x, float y, float z) {
            GlStateManager.scale(x, y, z);
        }
    }
}
