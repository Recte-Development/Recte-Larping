package cc.recte.forge.camera;

import cc.recte.module.impl.Waypoints;
import cc.recte.module.impl.camera.CameraFrame;
import cc.recte.module.impl.camera.WaypointMarkers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.ContextCapabilities;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL32;
import org.lwjgl.opengl.GLContext;

import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Hands Waypoints the frame's camera where Forge posts RenderWorldLastEvent, after the world and before the hand,
 * and draws the markers it emits over everything there. The model-view at that point holds the camera, with the
 * render origin at the viewer's interpolated feet.
 */
public final class WaypointRenderer implements WaypointMarkers.Sink {
    private static final WaypointRenderer INSTANCE = new WaypointRenderer();
    /** Corners of the unit cube's faces, x y z four times per face. */
    private static final int[][] CUBE_FACES = {
            {0, 0, 0, 1, 0, 0, 1, 0, 1, 0, 0, 1},
            {0, 1, 0, 0, 1, 1, 1, 1, 1, 1, 1, 0},
            {0, 0, 0, 0, 1, 0, 1, 1, 0, 1, 0, 0},
            {0, 0, 1, 1, 0, 1, 1, 1, 1, 0, 1, 1},
            {0, 0, 0, 0, 0, 1, 0, 1, 1, 0, 1, 0},
            {1, 0, 0, 1, 1, 0, 1, 1, 1, 1, 0, 1}};

    private final FloatBuffer modelView = BufferUtils.createFloatBuffer(16);
    private final FloatBuffer projection = BufferUtils.createFloatBuffer(16);
    private final CameraFrame frame = new CameraFrame();
    private final List<Line> lines = new ArrayList<Line>();
    private final List<int[]> fills = new ArrayList<int[]>();

    private WaypointRenderer() {
    }

    public static void render(Waypoints waypoints) {
        Minecraft mc = Minecraft.getMinecraft();
        INSTANCE.capture(mc);
        waypoints.renderWorld(INSTANCE.frame, INSTANCE);
        INSTANCE.draw(mc);
    }

    private void capture(Minecraft mc) {
        RenderManager renderManager = mc.getRenderManager();
        GlStateManager.getFloat(GL11.GL_MODELVIEW_MATRIX, modelView);
        GlStateManager.getFloat(GL11.GL_PROJECTION_MATRIX, projection);
        FloatBuffer m = modelView;
        float tx = m.get(12);
        float ty = m.get(13);
        float tz = m.get(14);
        frame.originX = renderManager.viewerPosX;
        frame.originY = renderManager.viewerPosY;
        frame.originZ = renderManager.viewerPosZ;
        frame.cameraX = frame.originX - (m.get(0) * tx + m.get(1) * ty + m.get(2) * tz);
        frame.cameraY = frame.originY - (m.get(4) * tx + m.get(5) * ty + m.get(6) * tz);
        frame.cameraZ = frame.originZ - (m.get(8) * tx + m.get(9) * ty + m.get(10) * tz);
        // The camera looks down its -Z axis: the model-view's third row, negated.
        frame.forwardX = -m.get(2);
        frame.forwardY = -m.get(6);
        frame.forwardZ = -m.get(10);
        for (int column = 0; column < 4; column++) {
            for (int row = 0; row < 4; row++) {
                float sum = 0;
                for (int k = 0; k < 4; k++) {
                    sum += projection.get(k * 4 + row) * m.get(column * 4 + k);
                }
                frame.viewProjection[column * 4 + row] = sum;
            }
        }
        frame.minY = 0;
        frame.maxY = mc.theWorld.getHeight();
    }

    @Override
    public void line(double x1, double y1, double z1, double x2, double y2, double z2, int argb, float width) {
        lines.add(new Line(x1, y1, z1, x2, y2, z2, argb, width));
    }

    @Override
    public void box(int x, int y, int z, int strokeArgb, float strokeWidth, int fillArgb) {
        fills.add(new int[] {x, y, z, fillArgb});
        int x1 = x + 1;
        int y1 = y + 1;
        int z1 = z + 1;
        line(x, y, z, x1, y, z, strokeArgb, strokeWidth);
        line(x, y, z, x, y1, z, strokeArgb, strokeWidth);
        line(x, y, z, x, y, z1, strokeArgb, strokeWidth);
        line(x1, y, z, x1, y1, z, strokeArgb, strokeWidth);
        line(x1, y1, z, x, y1, z, strokeArgb, strokeWidth);
        line(x, y1, z, x, y1, z1, strokeArgb, strokeWidth);
        line(x, y1, z1, x, y, z1, strokeArgb, strokeWidth);
        line(x, y, z1, x1, y, z1, strokeArgb, strokeWidth);
        line(x1, y, z1, x1, y, z, strokeArgb, strokeWidth);
        line(x, y1, z1, x1, y1, z1, strokeArgb, strokeWidth);
        line(x1, y, z1, x1, y1, z1, strokeArgb, strokeWidth);
        line(x1, y1, z, x1, y1, z1, strokeArgb, strokeWidth);
    }

    /**
     * Draws the fills, then the lines grouped by width, without depth testing and with depth clamped so beams past
     * the far plane are not cut off. Restores the state the world pass left.
     */
    private void draw(Minecraft mc) {
        if (lines.isEmpty() && fills.isEmpty()) {
            return;
        }
        boolean fog = GL11.glIsEnabled(GL11.GL_FOG);
        boolean lightmap = isLightmapEnabled();
        ContextCapabilities capabilities = GLContext.getCapabilities();
        boolean depthClamp = capabilities.OpenGL32 || capabilities.GL_ARB_depth_clamp;
        mc.entityRenderer.disableLightmap();
        GlStateManager.disableFog();
        GlStateManager.disableLighting();
        GlStateManager.disableTexture2D();
        GlStateManager.disableAlpha();
        GlStateManager.disableCull();
        GlStateManager.disableDepth();
        GlStateManager.depthMask(false);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        if (depthClamp) {
            GL11.glEnable(GL32.GL_DEPTH_CLAMP);
        }
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer buffer = tessellator.getWorldRenderer();
        if (!fills.isEmpty()) {
            buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
            for (int[] fill : fills) {
                for (int[] face : CUBE_FACES) {
                    for (int corner = 0; corner < face.length; corner += 3) {
                        vertex(buffer, fill[0] + face[corner], fill[1] + face[corner + 1], fill[2] + face[corner + 2],
                                fill[3]);
                    }
                }
            }
            tessellator.draw();
        }
        lines.sort(Comparator.comparingDouble(line -> line.width));
        for (int start = 0; start < lines.size(); ) {
            float width = lines.get(start).width;
            GL11.glLineWidth(width);
            buffer.begin(GL11.GL_LINES, DefaultVertexFormats.POSITION_COLOR);
            int end = start;
            for (; end < lines.size() && lines.get(end).width == width; end++) {
                Line line = lines.get(end);
                vertex(buffer, line.x1, line.y1, line.z1, line.argb);
                vertex(buffer, line.x2, line.y2, line.z2, line.argb);
            }
            tessellator.draw();
            start = end;
        }
        lines.clear();
        fills.clear();
        GL11.glLineWidth(1);
        if (depthClamp) {
            GL11.glDisable(GL32.GL_DEPTH_CLAMP);
        }
        GlStateManager.disableBlend();
        GlStateManager.depthMask(true);
        GlStateManager.enableDepth();
        GlStateManager.enableCull();
        GlStateManager.enableAlpha();
        GlStateManager.enableTexture2D();
        if (fog) {
            GlStateManager.enableFog();
        }
        // Restored rather than turned on, as the effect renderer does: vanilla usually has it off here.
        if (lightmap) {
            mc.entityRenderer.enableLightmap();
        }
    }

    private void vertex(WorldRenderer buffer, double x, double y, double z, int argb) {
        buffer.pos(x - frame.originX, y - frame.originY, z - frame.originZ)
                .color(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, argb >>> 24).endVertex();
    }

    private static boolean isLightmapEnabled() {
        GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
        boolean enabled = GL11.glIsEnabled(GL11.GL_TEXTURE_2D);
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        return enabled;
    }

    private static final class Line {
        final double x1;
        final double y1;
        final double z1;
        final double x2;
        final double y2;
        final double z2;
        final int argb;
        final float width;

        Line(double x1, double y1, double z1, double x2, double y2, double z2, int argb, float width) {
            this.x1 = x1;
            this.y1 = y1;
            this.z1 = z1;
            this.x2 = x2;
            this.y2 = y2;
            this.z2 = z2;
            this.argb = argb;
            this.width = width;
        }
    }
}
