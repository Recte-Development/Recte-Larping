package cc.recte.forge.effects;

import cc.recte.Recte;
import cc.recte.module.impl.effect.EffectFrame;
import cc.recte.module.impl.effect.Effects;
import cc.recte.module.impl.effect.Mesh;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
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
    private static final EffectFrame FRAME = new EffectFrame();
    private static final Mesh MESH = new Mesh();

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
        draw(mc);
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
        FRAME.partialTicks = partialTicks;
        FRAME.firstPerson = mc.gameSettings.thirdPersonView == 0 && mc.getRenderViewEntity() == mc.thePlayer;
    }

    private static void draw(Minecraft mc) {
        boolean empty = true;
        for (Mesh.Layer layer : Mesh.Layer.values()) {
            empty &= MESH.buffer(layer).vertexCount() == 0;
        }
        if (empty) {
            return;
        }
        boolean fog = GL11.glIsEnabled(GL11.GL_FOG);
        mc.getTextureManager().bindTexture(ATLAS);
        mc.entityRenderer.disableLightmap();
        GlStateManager.disableFog();
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.disableAlpha();
        GlStateManager.enableBlend();
        GlStateManager.depthMask(false);
        GlStateManager.depthFunc(GL11.GL_LEQUAL);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer buffer = tessellator.getWorldRenderer();
        for (Mesh.Layer layer : Mesh.Layer.values()) {
            Mesh.Buffer vertices = MESH.buffer(layer);
            int count = vertices.vertexCount();
            if (count == 0) {
                continue;
            }
            if (layer.depthTested) {
                GlStateManager.enableDepth();
            } else {
                GlStateManager.disableDepth();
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
        GlStateManager.enableDepth();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.depthMask(true);
        GlStateManager.disableBlend();
        GlStateManager.enableAlpha();
        GlStateManager.enableCull();
        if (fog) {
            GlStateManager.enableFog();
        }
        mc.entityRenderer.enableLightmap();
    }
}
