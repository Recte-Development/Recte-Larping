package cc.recte.forge.chams;

import cc.recte.module.impl.chams.ColorBuffer;
import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.opengl.GL11;

/** World geometry of the chams modules, drawn with plain GL between saved attributes. */
final class ChamsGl {
    private ChamsGl() {
    }

    /**
     * Blended, depth-tested quads in the current model-view, untextured, unlit and unfogged, without depth writes:
     * the vertex colors carry the shading.
     */
    static void drawColorQuads(ColorBuffer quads) {
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT
                | GL11.GL_TEXTURE_BIT | GL11.GL_CURRENT_BIT);
        OpenGlHelper.setActiveTexture(OpenGlHelper.lightmapTexUnit);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_FOG);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glDepthFunc(GL11.GL_LEQUAL);
        GL11.glDepthMask(false);
        GL11.glBegin(GL11.GL_QUADS);
        for (int i = 0; i < quads.vertexCount(); i++) {
            int argb = quads.color(i);
            GL11.glColor4ub((byte) (argb >> 16), (byte) (argb >> 8), (byte) argb, (byte) (argb >>> 24));
            GL11.glVertex3f(quads.x(i), quads.y(i), quads.z(i));
        }
        GL11.glEnd();
        GL11.glPopAttrib();
    }
}
