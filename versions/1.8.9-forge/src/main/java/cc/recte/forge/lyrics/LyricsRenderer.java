package cc.recte.forge.lyrics;

import cc.recte.font.Page;
import cc.recte.module.impl.WorldLyrics;
import cc.recte.module.impl.lyrics.LyricsFrame;
import cc.recte.module.impl.lyrics.LyricsWorld;
import cc.recte.module.impl.lyrics.TextMesh;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL14;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.IdentityHashMap;
import java.util.Map;

/** Draws World Lyrics at the end of the world pass, before the hand. */
public final class LyricsRenderer {
    private static final LyricsFrame FRAME = new LyricsFrame();
    private static final FloatBuffer MATRIX = BufferUtils.createFloatBuffer(16);
    private static final Map<Page, PageTexture> PAGES = new IdentityHashMap<Page, PageTexture>();
    private static final LyricsWorld BLOCKS = LyricsRenderer::blockDistance;
    private static IntBuffer upload;

    private LyricsRenderer() {
    }

    public static void render(float partialTicks) {
        WorldLyrics lyrics = WorldLyrics.active();
        Minecraft mc = Minecraft.getMinecraft();
        Entity viewer = mc.getRenderViewEntity();
        if (lyrics == null || mc.theWorld == null || mc.thePlayer == null || viewer == null) {
            return;
        }
        // The world pass leaves the model-view at the camera, with the render origin at the viewer's interpolated
        // feet: its rows are the camera axes, and its translation gives the eye relative to that origin.
        RenderManager renderManager = mc.getRenderManager();
        GlStateManager.getFloat(GL11.GL_MODELVIEW_MATRIX, MATRIX);
        FloatBuffer m = MATRIX;
        double eyeX = -(m.get(0) * m.get(12) + m.get(1) * m.get(13) + m.get(2) * m.get(14));
        double eyeY = -(m.get(4) * m.get(12) + m.get(5) * m.get(13) + m.get(6) * m.get(14));
        double eyeZ = -(m.get(8) * m.get(12) + m.get(9) * m.get(13) + m.get(10) * m.get(14));
        FRAME.cameraX = renderManager.viewerPosX + eyeX;
        FRAME.cameraY = renderManager.viewerPosY + eyeY;
        FRAME.cameraZ = renderManager.viewerPosZ + eyeZ;
        float yaw = viewer.prevRotationYaw + (viewer.rotationYaw - viewer.prevRotationYaw) * partialTicks;
        float pitch = viewer.prevRotationPitch + (viewer.rotationPitch - viewer.prevRotationPitch) * partialTicks;
        boolean frontView = mc.gameSettings.thirdPersonView == 2;
        FRAME.rotation(frontView ? yaw + 180 : yaw, frontView ? -pitch : pitch);
        GlStateManager.getFloat(GL11.GL_PROJECTION_MATRIX, MATRIX);
        FRAME.tanHalfFovX = 1 / MATRIX.get(0);
        FRAME.tanHalfFovY = 1 / MATRIX.get(5);
        FRAME.paused = mc.isGamePaused();
        FRAME.alive = mc.thePlayer.isEntityAlive();
        FRAME.world = mc.theWorld;
        FRAME.player = mc.thePlayer;
        TextMesh mesh = lyrics.frame(FRAME, BLOCKS);
        if (mesh != null) {
            draw(mc, mesh, eyeX, eyeY, eyeZ);
        }
    }

    private static double blockDistance(double x, double y, double z, double dx, double dy, double dz, double max) {
        WorldClient world = Minecraft.getMinecraft().theWorld;
        BlockPos start = new BlockPos(x, y, z);
        BlockPos end = new BlockPos(x + dx * max, y + dy * max, z + dz * max);
        if (!world.isBlockLoaded(start) || !world.isBlockLoaded(end)) {
            return Double.NaN;
        }
        Vec3 from = new Vec3(x, y, z);
        MovingObjectPosition hit = world.rayTraceBlocks(from, new Vec3(x + dx * max, y + dy * max, z + dz * max),
                false, true, false);
        // A hit in the block the ray starts in means the camera is inside it.
        if (hit == null || hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK
                || hit.getBlockPos().equals(start)) {
            return Double.NaN;
        }
        return from.distanceTo(hit.hitVec);
    }

    /** Draws the camera-relative mesh at the eye, then restores the state the world pass expects. */
    private static void draw(Minecraft mc, TextMesh mesh, double eyeX, double eyeY, double eyeZ) {
        boolean fog = GL11.glIsEnabled(GL11.GL_FOG);
        boolean lightmap = isLightmapEnabled();
        mc.entityRenderer.disableLightmap();
        GlStateManager.pushMatrix();
        GlStateManager.translate(eyeX, eyeY, eyeZ);
        GlStateManager.disableFog();
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.disableAlpha();
        GlStateManager.enableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.depthMask(false);
        if (mesh.throughWalls()) {
            GlStateManager.disableDepth();
        } else {
            GlStateManager.enableDepth();
            GlStateManager.depthFunc(GL11.GL_LEQUAL);
        }
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE,
                GL11.GL_ONE_MINUS_SRC_ALPHA);
        drawLayer(mesh, TextMesh.Layer.TEXT);
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
        drawLayer(mesh, TextMesh.Layer.GLOW);
        GlStateManager.popMatrix();
        GlStateManager.enableDepth();
        GlStateManager.depthFunc(GL11.GL_LEQUAL);
        GlStateManager.depthMask(true);
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GlStateManager.disableBlend();
        GlStateManager.enableAlpha();
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
        GlStateManager.enableCull();
        if (fog) {
            GlStateManager.enableFog();
        }
        if (lightmap) {
            mc.entityRenderer.enableLightmap();
        }
    }

    /** One batch per run of quads on the same atlas page. */
    private static void drawLayer(TextMesh mesh, TextMesh.Layer layer) {
        TextMesh.Buffer quads = mesh.buffer(layer);
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer buffer = tessellator.getWorldRenderer();
        int page = -1;
        for (int i = 0; i < quads.vertexCount(); i++) {
            if (quads.page(i) != page) {
                if (page >= 0) {
                    tessellator.draw();
                }
                page = quads.page(i);
                bindPage(mesh.atlas().page(page));
                buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
            }
            int argb = quads.color(i);
            buffer.pos(quads.x(i), quads.y(i), quads.z(i)).tex(quads.u(i), quads.v(i))
                    .color(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, argb >>> 24).endVertex();
        }
        if (page >= 0) {
            tessellator.draw();
        }
    }

    /** Binds the page's texture, uploading it again if glyphs were added since. */
    private static void bindPage(Page page) {
        PageTexture texture = PAGES.get(page);
        if (texture == null) {
            texture = new PageTexture(GL11.glGenTextures());
            PAGES.put(page, texture);
        }
        GlStateManager.bindTexture(texture.id);
        int version = page.version();
        if (texture.version == version) {
            return;
        }
        int[] argb = page.argb();
        if (upload == null || upload.capacity() < argb.length) {
            upload = BufferUtils.createIntBuffer(argb.length);
        }
        upload.clear();
        upload.put(argb);
        upload.flip();
        // Linear filtering with one mipmap level, which is as far as the atlas pads its glyphs.
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 1);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL14.GL_GENERATE_MIPMAP, GL11.GL_TRUE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, page.width(), page.height(), 0, GL12.GL_BGRA,
                GL12.GL_UNSIGNED_INT_8_8_8_8_REV, upload);
        texture.version = version;
    }

    private static boolean isLightmapEnabled() {
        GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
        boolean enabled = GL11.glIsEnabled(GL11.GL_TEXTURE_2D);
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        return enabled;
    }

    private static final class PageTexture {
        final int id;
        int version = -1;

        PageTexture(int id) {
            this.id = id;
        }
    }
}
