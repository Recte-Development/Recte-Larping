package cc.recte.forge.anim;

import cc.recte.Recte;
import cc.recte.module.impl.Emotes;
import cc.recte.module.impl.Yart;
import cc.recte.module.impl.anim.PropFrame;
import cc.recte.module.impl.anim.PropScene;
import cc.recte.module.impl.anim.WorldProps;
import cc.recte.module.impl.anim.YartSmoke;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MathHelper;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.vector.Matrix4f;

import java.nio.FloatBuffer;
import java.util.Map;

/** Draws the emote props that stand in the world and Yart's smoke after the world, before the hand. */
public final class PropStage {
    private static final PropFrame FRAME = new PropFrame();
    private static final PropScene SCENE = new PropScene();
    private static final YartSmoke SMOKE = new YartSmoke();
    private static final FloatBuffer MODEL_VIEW = BufferUtils.createFloatBuffer(16);
    private static Matrix4f view;

    private PropStage() {
    }

    /** The camera's rotation from the last world pass, for props that need the world's directions. */
    static Matrix4f viewRotation() {
        return view;
    }

    public static void render(float partialTicks) {
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayerSP player = mc.thePlayer;
        WorldClient world = mc.theWorld;
        SCENE.clear();
        MODEL_VIEW.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MODEL_VIEW);
        FloatBuffer m = MODEL_VIEW;
        Matrix4f rotation = new Matrix4f();
        rotation.load(m);
        m.rewind();
        rotation.m30 = 0f;
        rotation.m31 = 0f;
        rotation.m32 = 0f;
        view = rotation;
        Yart yart = Recte.modules().get(Yart.class);
        if (player == null || world == null) {
            FRAME.world = null;
            SMOKE.build(yart, FRAME, SCENE);
            return;
        }
        // The world pass leaves the model-view at the camera, with the render origin at the viewer's feet.
        RenderManager renderManager = mc.getRenderManager();
        float tx = m.get(12);
        float ty = m.get(13);
        float tz = m.get(14);
        double originX = renderManager.viewerPosX;
        double originY = renderManager.viewerPosY;
        double originZ = renderManager.viewerPosZ;
        FRAME.cameraX = originX - (m.get(0) * tx + m.get(1) * ty + m.get(2) * tz);
        FRAME.cameraY = originY - (m.get(4) * tx + m.get(5) * ty + m.get(6) * tz);
        FRAME.cameraZ = originZ - (m.get(8) * tx + m.get(9) * ty + m.get(10) * tz);
        FRAME.rightX = m.get(0);
        FRAME.rightY = m.get(4);
        FRAME.rightZ = m.get(8);
        FRAME.upX = m.get(1);
        FRAME.upY = m.get(5);
        FRAME.upZ = m.get(9);
        FRAME.partialTicks = partialTicks;
        FRAME.feetX = player.prevPosX + (player.posX - player.prevPosX) * partialTicks;
        FRAME.feetY = player.prevPosY + (player.posY - player.prevPosY) * partialTicks;
        FRAME.feetZ = player.prevPosZ + (player.posZ - player.prevPosZ) * partialTicks;
        FRAME.avatarScale = 1f;
        FRAME.headYaw = player.prevRotationYawHead
                + MathHelper.wrapAngleTo180_float(player.rotationYawHead - player.prevRotationYawHead) * partialTicks;
        FRAME.crouching = player.isSneaking();
        FRAME.firstPerson = mc.gameSettings.thirdPersonView == 0 && mc.getRenderViewEntity() == player;
        FRAME.world = world;
        FRAME.gameTime = world.getTotalWorldTime() + partialTicks;
        FRAME.light = (x, y, z) -> world.getLightFromNeighbors(new BlockPos(x, y, z));
        WorldProps.build(Recte.modules().get(Emotes.class), FRAME, SCENE);
        SMOKE.build(yart, FRAME, SCENE);
        if (!SCENE.isEmpty()) {
            GlStateManager.pushMatrix();
            GlStateManager.translate(FRAME.cameraX - originX, FRAME.cameraY - originY, FRAME.cameraZ - originZ);
            draw(mc);
            GlStateManager.popMatrix();
        }
    }

    private static void draw(Minecraft mc) {
        boolean fog = GL11.glIsEnabled(GL11.GL_FOG);
        boolean lightmap = isLightmapEnabled();
        mc.entityRenderer.disableLightmap();
        GlStateManager.disableFog();
        GlStateManager.disableLighting();
        GlStateManager.depthFunc(GL11.GL_LEQUAL);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        GlStateManager.enableCull();
        GlStateManager.disableBlend();
        GlStateManager.enableAlpha();
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.002f);
        for (Map.Entry<String, PropScene.Vertices> entry : SCENE.solids()) {
            if (entry.getValue().count() > 0) {
                PropHands.bind(entry.getKey());
                textured(GL11.GL_TRIANGLES, entry.getValue());
            }
        }

        GlStateManager.disableCull();
        GlStateManager.depthMask(false);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE,
                GL11.GL_ONE_MINUS_SRC_ALPHA);
        PropScene.Vertices shapes = SCENE.shapes();
        if (shapes.count() > 0) {
            GlStateManager.disableTexture2D();
            WorldRenderer buffer = Tessellator.getInstance().getWorldRenderer();
            buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
            for (int i = 0; i < shapes.count(); i++) {
                int argb = shapes.color(i);
                buffer.pos(shapes.x(i), shapes.y(i), shapes.z(i))
                        .color(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, argb >>> 24).endVertex();
            }
            Tessellator.getInstance().draw();
            GlStateManager.enableTexture2D();
        }
        if (SCENE.sprites().count() > 0 || SCENE.glows().count() > 0) {
            PropHands.bind(PropScene.SPRITE_ATLAS);
            textured(GL11.GL_QUADS, SCENE.sprites());
            GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
            textured(GL11.GL_QUADS, SCENE.glows());
        }

        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.depthMask(true);
        GlStateManager.disableBlend();
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1f);
        GlStateManager.enableCull();
        GlStateManager.color(1f, 1f, 1f, 1f);
        if (fog) {
            GlStateManager.enableFog();
        }
        // Restored rather than turned on: vanilla usually has it off here.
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

    private static void textured(int mode, PropScene.Vertices vertices) {
        if (vertices.count() == 0) {
            return;
        }
        WorldRenderer buffer = Tessellator.getInstance().getWorldRenderer();
        buffer.begin(mode, DefaultVertexFormats.POSITION_TEX_COLOR);
        for (int i = 0; i < vertices.count(); i++) {
            int argb = vertices.color(i);
            buffer.pos(vertices.x(i), vertices.y(i), vertices.z(i)).tex(vertices.u(i), vertices.v(i))
                    .color(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, argb >>> 24).endVertex();
        }
        Tessellator.getInstance().draw();
    }
}
