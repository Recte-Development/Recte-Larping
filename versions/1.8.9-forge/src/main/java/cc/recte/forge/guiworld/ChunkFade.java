package cc.recte.forge.guiworld;

import cc.recte.module.impl.GuiAnimation;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;

/**
 * GUI Animation with Native Chunks off, for versions with no chunk fade of their own: a chunk that has just got
 * its blocks is blended over what is behind it, by a constant alpha that follows the chosen curve. The nearest
 * chunks draw first, so a fading one shows the sky through it, as modern versions fade chunks out of the fog.
 * Translucent layers keep their own blending and appear at once.
 */
public final class ChunkFade {
    private static boolean translucentLayer;
    private static boolean blending;

    private ChunkFade() {
    }

    public static long now() {
        return System.nanoTime() / 1_000_000L;
    }

    public static void startLayer(boolean translucent) {
        translucentLayer = translucent;
    }

    /** Before each chunk of the layer is drawn; {@code shownSince} is 0 for a chunk not yet shown. */
    public static void beforeChunk(long shownSince) {
        GuiAnimation animation = GuiAnimation.active();
        float visible = animation == null || !animation.animatesChunks() || translucentLayer || shownSince == 0 ? 1f
                : animation.chunkVisibility(now() - shownSince);
        if (visible < 1f) {
            if (!blending) {
                GlStateManager.enableBlend();
                GlStateManager.tryBlendFuncSeparate(GL11.GL_CONSTANT_ALPHA, GL11.GL_ONE_MINUS_CONSTANT_ALPHA,
                        GL11.GL_ONE, GL11.GL_ZERO);
                blending = true;
            }
            GL14.glBlendColor(0f, 0f, 0f, visible);
        } else if (blending) {
            endBlending();
        }
    }

    public static void endLayer() {
        if (blending) {
            endBlending();
        }
    }

    private static void endBlending() {
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GlStateManager.disableBlend();
        blending = false;
    }
}
