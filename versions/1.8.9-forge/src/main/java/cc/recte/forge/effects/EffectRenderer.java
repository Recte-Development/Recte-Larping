package cc.recte.forge.effects;

import cc.recte.Recte;
import cc.recte.module.impl.effect.EffectFrame;
import cc.recte.module.impl.effect.Effects;
import cc.recte.module.impl.effect.Mesh;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import java.nio.FloatBuffer;

/** Draws the effect mesh at the end of the world pass, before the hand. */
public final class EffectRenderer {
    private static final ResourceLocation ATLAS = new ResourceLocation(Recte.MOD_ID, Mesh.ATLAS);
    private static final FloatBuffer MODEL_VIEW = BufferUtils.createFloatBuffer(16);
    private static final FloatBuffer PROJECTION = BufferUtils.createFloatBuffer(16);
    private static final EffectFrame FRAME = new EffectFrame();
    private static final Mesh MESH = new Mesh();
    private static ModelPlayer wideModel;
    private static ModelPlayer slimModel;

    private EffectRenderer() {
    }

    public static void render(float partialTicks) {
        Minecraft mc = Minecraft.getMinecraft();
        ForgeEffectWorld world = ForgeEffectWorld.INSTANCE;
        if (!world.isLoaded()) {
            return;
        }
        fillFrame(mc, partialTicks);
        FRAME.player = world.player();
        Effects.render(FRAME, MESH, mc.isGamePaused());
        draw(mc, MESH);
    }

    /**
     * The world pass leaves the model-view at the camera with the render origin at the viewer's interpolated feet:
     * its rows are the camera axes, and its translation gives the eye relative to that origin.
     */
    private static void fillFrame(Minecraft mc, float partialTicks) {
        RenderManager renderManager = mc.getRenderManager();
        GlStateManager.getFloat(GL11.GL_MODELVIEW_MATRIX, MODEL_VIEW);
        FloatBuffer m = MODEL_VIEW;
        float tx = m.get(12);
        float ty = m.get(13);
        float tz = m.get(14);
        FRAME.originX = renderManager.viewerPosX;
        FRAME.originY = renderManager.viewerPosY;
        FRAME.originZ = renderManager.viewerPosZ;
        FRAME.cameraX = FRAME.originX - (m.get(0) * tx + m.get(1) * ty + m.get(2) * tz);
        FRAME.cameraY = FRAME.originY - (m.get(4) * tx + m.get(5) * ty + m.get(6) * tz);
        FRAME.cameraZ = FRAME.originZ - (m.get(8) * tx + m.get(9) * ty + m.get(10) * tz);
        FRAME.rightX = m.get(0);
        FRAME.rightY = m.get(4);
        FRAME.rightZ = m.get(8);
        FRAME.upX = m.get(1);
        FRAME.upY = m.get(5);
        FRAME.upZ = m.get(9);
        GlStateManager.getFloat(GL11.GL_PROJECTION_MATRIX, PROJECTION);
        FRAME.tanHalfFov = 1f / PROJECTION.get(5);
        FRAME.aspect = PROJECTION.get(5) / PROJECTION.get(0);
        FRAME.partialTicks = partialTicks;
        FRAME.firstPerson = mc.gameSettings.thirdPersonView == 0 && mc.getRenderViewEntity() == mc.thePlayer;
    }

    /** Draws a mesh relative to the current model-view, then restores the GL state the world pass expects. */
    static void draw(Minecraft mc, Mesh mesh) {
        boolean quads = false;
        for (Mesh.Layer layer : Mesh.Layer.values()) {
            quads |= mesh.buffer(layer).vertexCount() > 0;
        }
        if (!quads && mesh.partCount() == 0) {
            return;
        }
        boolean fog = GL11.glIsEnabled(GL11.GL_FOG);
        boolean lightmap = isLightmapEnabled();
        mc.entityRenderer.disableLightmap();
        GlStateManager.disableFog();
        GlStateManager.disableLighting();
        GlStateManager.enableBlend();
        GlStateManager.depthFunc(GL11.GL_LEQUAL);
        if (mesh.partCount() > 0) {
            drawParts(mc, mesh);
        }
        if (quads) {
            drawQuads(mc, mesh);
        }
        GlStateManager.enableDepth();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.depthMask(true);
        GlStateManager.disableBlend();
        GlStateManager.enableAlpha();
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
        GlStateManager.enableCull();
        GlStateManager.color(1f, 1f, 1f, 1f);
        if (fog) {
            GlStateManager.enableFog();
        }
        // Restored rather than turned on: at this point vanilla usually has it off, and the 2D pass that follows
        // when no hand is drawn (third person, F1) would otherwise be multiplied by the lightmap.
        if (lightmap) {
            mc.entityRenderer.enableLightmap();
        }
    }

    private static boolean isLightmapEnabled() {
        GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
        boolean enabled = GL11.glIsEnabled(GL11.GL_TEXTURE_2D);
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        return enabled;
    }

    private static void drawQuads(Minecraft mc, Mesh mesh) {
        mc.getTextureManager().bindTexture(ATLAS);
        GlStateManager.disableAlpha();
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer buffer = tessellator.getWorldRenderer();
        for (Mesh.Layer layer : Mesh.Layer.values()) {
            Mesh.Buffer vertices = mesh.buffer(layer);
            int count = vertices.vertexCount();
            if (count == 0) {
                continue;
            }
            if (layer.depthTested) {
                GlStateManager.enableDepth();
            } else {
                GlStateManager.disableDepth();
            }
            GlStateManager.depthMask(layer.solid);
            if (layer.solid) {
                GlStateManager.enableCull();
            } else {
                GlStateManager.disableCull();
            }
            if (layer.additive) {
                GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
            } else {
                GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE,
                        GL11.GL_ONE_MINUS_SRC_ALPHA);
            }
            buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
            for (int i = 0; i < count; i++) {
                int argb = vertices.color(i);
                buffer.pos(vertices.x(i), vertices.y(i), vertices.z(i))
                        .tex(vertices.u(i), vertices.v(i))
                        .color(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, argb >>> 24)
                        .endVertex();
            }
            tessellator.draw();
        }
    }

    /** Player model parts from finishers, fullbright and translucent, in their rest pose. */
    private static void drawParts(Minecraft mc, Mesh mesh) {
        if (wideModel == null) {
            wideModel = new ModelPlayer(0f, false);
            slimModel = new ModelPlayer(0f, true);
        }
        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        GlStateManager.enableCull();
        GlStateManager.enableAlpha();
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.004F);
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE,
                GL11.GL_ONE_MINUS_SRC_ALPHA);
        for (int i = 0; i < mesh.partCount(); i++) {
            Mesh.PartDraw draw = mesh.part(i);
            ModelPlayer model = draw.avatar.slim ? slimModel : wideModel;
            mc.getTextureManager().bindTexture((ResourceLocation) draw.avatar.skin);
            int argb = draw.argb;
            GlStateManager.color((argb >> 16 & 0xFF) / 255f, (argb >> 8 & 0xFF) / 255f, (argb & 0xFF) / 255f,
                    (argb >>> 24) / 255f);
            GlStateManager.pushMatrix();
            GlStateManager.translate(draw.x, draw.y, draw.z);
            GlStateManager.rotate(180f - (float) Math.toDegrees(draw.yaw), 0f, 1f, 0f);
            GlStateManager.rotate((float) Math.toDegrees(draw.rotX), 1f, 0f, 0f);
            GlStateManager.rotate((float) Math.toDegrees(draw.rotY), 0f, 1f, 0f);
            GlStateManager.rotate((float) Math.toDegrees(draw.rotZ), 0f, 0f, 1f);
            float scale = 0.9375f * draw.scale;
            GlStateManager.scale(-scale * draw.stretchX, -scale * draw.stretchY, scale * draw.stretchZ);
            GlStateManager.translate(-draw.part.boxX(draw.avatar.slim) / 16f, -draw.part.boxY / 16f, 0f);
            box(model, draw).render(0.0625f);
            if ((draw.avatar.layers & draw.part.layer) != 0) {
                layer(model, draw).render(0.0625f);
            }
            GlStateManager.popMatrix();
        }
    }

    private static ModelRenderer box(ModelPlayer model, Mesh.PartDraw draw) {
        switch (draw.part) {
            case HEAD:
                return model.bipedHead;
            case BODY:
                return model.bipedBody;
            case RIGHT_ARM:
                return model.bipedRightArm;
            case LEFT_ARM:
                return model.bipedLeftArm;
            case RIGHT_LEG:
                return model.bipedRightLeg;
            default:
                return model.bipedLeftLeg;
        }
    }

    private static ModelRenderer layer(ModelPlayer model, Mesh.PartDraw draw) {
        switch (draw.part) {
            case HEAD:
                return model.bipedHeadwear;
            case BODY:
                return model.bipedBodyWear;
            case RIGHT_ARM:
                return model.bipedRightArmwear;
            case LEFT_ARM:
                return model.bipedLeftArmwear;
            case RIGHT_LEG:
                return model.bipedRightLegwear;
            default:
                return model.bipedLeftLegwear;
        }
    }
}
