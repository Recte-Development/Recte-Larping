package cc.recte.forge.terrain;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL14;

import java.nio.ByteBuffer;

/** Copies of the bound framebuffer's color and depth, for passes that read the scene while drawing over it. */
final class SceneCopy {
    int color;
    int depth;
    /** Copied during the current frame. */
    boolean captured;
    private int width;
    private int height;

    void copy(int width, int height) {
        GL11.glPushAttrib(GL11.GL_TEXTURE_BIT);
        if (color == 0) {
            color = GL11.glGenTextures();
            depth = GL11.glGenTextures();
        }
        if (width != this.width || height != this.height) {
            allocate(color, GL11.GL_RGBA8, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, GL11.GL_LINEAR, width, height);
            allocate(depth, GL14.GL_DEPTH_COMPONENT24, GL11.GL_DEPTH_COMPONENT, GL11.GL_UNSIGNED_INT, GL11.GL_NEAREST,
                    width, height);
            this.width = width;
            this.height = height;
        }
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, color);
        GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, depth);
        GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height);
        GL11.glPopAttrib();
        captured = true;
    }

    private static void allocate(int texture, int internalFormat, int format, int type, int filter, int width,
                                 int height) {
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, filter);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, filter);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, internalFormat, width, height, 0, format, type, (ByteBuffer) null);
    }

    void delete() {
        captured = false;
        if (color != 0) {
            GL11.glDeleteTextures(color);
            GL11.glDeleteTextures(depth);
            color = 0;
            depth = 0;
            width = 0;
            height = 0;
        }
    }
}
