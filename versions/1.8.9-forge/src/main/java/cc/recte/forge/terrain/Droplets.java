package cc.recte.forge.terrain;

import cc.recte.module.impl.terrain.VolumetricWater;
import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;

/**
 * Draws Realistic Water's Volumetric droplets: sphere impostors into a mask framebuffer that starts from the
 * scene's depth, then one composite pass that turns the mask into a liquid surface over the scene.
 */
final class Droplets {
    /** Per vertex: the square's corner, then the droplet's camera-relative center and radius. */
    private static final int FLOATS_PER_VERTEX = 6;
    private static final FloatBuffer VERTICES =
            BufferUtils.createFloatBuffer(VolumetricWater.MAX_DROPLETS * 4 * FLOATS_PER_VERTEX);
    private static final float[] CORNERS = {-1, -1, 1, -1, 1, 1, -1, 1};
    private static int framebuffer;
    private static int mask;
    private static int maskDepth;
    private static int width;
    private static int height;

    private Droplets() {
    }

    /**
     * With the caller saving GL state; the scene framebuffer is bound on entry and again on return, and
     * {@code scene} holds its copies.
     */
    static void drawMask(VolumetricWater droplets, LegacyProgram surface, double cameraX, double cameraY,
                         double cameraZ, float partialTicks, int targetWidth, int targetHeight, Runnable rebindScene) {
        if (framebuffer == 0 || width != targetWidth || height != targetHeight) {
            delete();
            create(targetWidth, targetHeight);
        }
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, maskDepth);
        GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height);
        OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, framebuffer);
        GL11.glClearColor(0, 0, 0, 0);
        GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glDepthFunc(GL11.GL_LEQUAL);
        GL11.glDepthMask(true);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        surface.use();
        VERTICES.clear();
        for (int i = 0; i < droplets.count(); i++) {
            float x = (float) (droplets.lerpX(i, partialTicks) - cameraX);
            float y = (float) (droplets.lerpY(i, partialTicks) - cameraY);
            float z = (float) (droplets.lerpZ(i, partialTicks) - cameraZ);
            for (int corner = 0; corner < 8; corner += 2) {
                VERTICES.put(CORNERS[corner]).put(CORNERS[corner + 1]).put(x).put(y).put(z)
                        .put((float) VolumetricWater.DROPLET_RADIUS);
            }
        }
        VERTICES.flip();
        int stride = FLOATS_PER_VERTEX * 4;
        VERTICES.position(0);
        GL11.glVertexPointer(2, stride, VERTICES);
        OpenGlHelper.setClientActiveTexture(OpenGlHelper.lightmapTexUnit);
        VERTICES.position(2);
        GL11.glTexCoordPointer(4, stride, VERTICES);
        GL11.glEnableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
        OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit);
        GL11.glEnableClientState(GL11.GL_VERTEX_ARRAY);
        GL11.glDrawArrays(GL11.GL_QUADS, 0, droplets.count() * 4);
        GL11.glDisableClientState(GL11.GL_VERTEX_ARRAY);
        OpenGlHelper.setClientActiveTexture(OpenGlHelper.lightmapTexUnit);
        GL11.glDisableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
        OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit);
        rebindScene.run();
    }

    /** The mask's color texture: droplet normals and coverage. */
    static int mask() {
        return mask;
    }

    static int maskDepth() {
        return maskDepth;
    }

    private static void create(int targetWidth, int targetHeight) {
        width = targetWidth;
        height = targetHeight;
        mask = texture(GL11.GL_RGBA8, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE);
        maskDepth = texture(GL14.GL_DEPTH_COMPONENT24, GL11.GL_DEPTH_COMPONENT, GL11.GL_UNSIGNED_INT);
        framebuffer = OpenGlHelper.glGenFramebuffers();
        OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, framebuffer);
        OpenGlHelper.glFramebufferTexture2D(OpenGlHelper.GL_FRAMEBUFFER, OpenGlHelper.GL_COLOR_ATTACHMENT0,
                GL11.GL_TEXTURE_2D, mask, 0);
        OpenGlHelper.glFramebufferTexture2D(OpenGlHelper.GL_FRAMEBUFFER, OpenGlHelper.GL_DEPTH_ATTACHMENT,
                GL11.GL_TEXTURE_2D, maskDepth, 0);
        int status = OpenGlHelper.glCheckFramebufferStatus(OpenGlHelper.GL_FRAMEBUFFER);
        if (status != OpenGlHelper.GL_FRAMEBUFFER_COMPLETE) {
            throw new IllegalStateException("Volumetric water's mask framebuffer is incomplete: status " + status);
        }
    }

    private static int texture(int internalFormat, int format, int type) {
        int texture = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, internalFormat, width, height, 0, format, type, (ByteBuffer) null);
        return texture;
    }

    static void delete() {
        if (framebuffer != 0) {
            OpenGlHelper.glDeleteFramebuffers(framebuffer);
            GL11.glDeleteTextures(mask);
            GL11.glDeleteTextures(maskDepth);
            framebuffer = 0;
            mask = 0;
            maskDepth = 0;
        }
    }

    /** Binds a texture to a unit for a pass; the caller's saved texture state restores the bindings. */
    static void bind(int unit, int texture) {
        GL13.glActiveTexture(GL13.GL_TEXTURE0 + unit);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
    }
}
