package cc.recte.forge.terrain;

import cc.recte.module.impl.terrain.SnowSimulation;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;

/** Draws Snow Ground's falling flakes as camera-facing crystals, depth tested against the scene. */
final class Snowfall {
    private Snowfall() {
    }

    /**
     * With the snowflake program in use and the caller saving GL state; {@code right} and {@code up} are the
     * camera's axes in the world.
     */
    static void draw(SnowSimulation flakes, double cameraX, double cameraY, double cameraZ, float[] right, float[] up) {
        GL11.glEnable(GL11.GL_BLEND);
        GL14.glBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glDepthMask(false);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer buffer = tessellator.getWorldRenderer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
        for (int i = 0; i < flakes.visibleCount(); i++) {
            double cos = Math.cos(flakes.rotation(i));
            double sin = Math.sin(flakes.rotation(i));
            double size = flakes.size(i);
            double x = flakes.x(i) - cameraX;
            double y = flakes.y(i) - cameraY;
            double z = flakes.z(i) - cameraZ;
            int argb = flakes.argb(i);
            for (int corner = 0; corner < 4; corner++) {
                int across = corner == 0 || corner == 3 ? -1 : 1;
                int down = corner < 2 ? -1 : 1;
                double a = (across * cos - down * sin) * size;
                double b = (across * sin + down * cos) * size;
                buffer.pos(x + right[0] * a + up[0] * b, y + right[1] * a + up[1] * b, z + right[2] * a + up[2] * b)
                        .tex((across + 1) * 0.5, (down + 1) * 0.5)
                        .color(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, argb >>> 24)
                        .endVertex();
            }
        }
        tessellator.draw();
    }
}
