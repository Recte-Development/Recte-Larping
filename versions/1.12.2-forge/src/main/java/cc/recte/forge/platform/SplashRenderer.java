package cc.recte.forge.platform;

import cc.recte.Recte;
import cc.recte.platform.Texture;
import org.lwjgl.opengl.GL11;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Draws with immediate-mode GL on whichever thread holds the GL context, such as Forge's splash thread, where
 * GlStateManager's cache of the client thread's state does not apply. A frame saves all the state it changes and
 * restores it at the end.
 */
public final class SplashRenderer extends GlRenderer {
    private final List<LoadedTexture> textures = new ArrayList<LoadedTexture>();

    /** Clears the window to black and sets up GUI coordinates of the scale factor over all of it. */
    public void beginFrame(int displayWidth, int displayHeight, int scaleFactor) {
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glViewport(0, 0, displayWidth, displayHeight);
        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        GL11.glOrtho(0, displayWidth / (double) scaleFactor, displayHeight / (double) scaleFactor, 0, -1, 1);
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glShadeModel(GL11.GL_SMOOTH);
        GL11.glClearColor(0, 0, 0, 1);
        GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
        startFrame(scaleFactor, displayHeight);
    }

    public void endFrame() {
        try {
            finishFrame();
        } finally {
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            GL11.glPopMatrix();
            GL11.glMatrixMode(GL11.GL_PROJECTION);
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    }

    /**
     * Loads {@code assets/recte/<path>} from the classpath into a texture of the current context. Call it inside a
     * frame, whose end restores the texture binding this changes. Throws {@link IllegalArgumentException} naming the
     * path if it does not exist.
     */
    public Texture loadTexture(String path) {
        String resource = "/assets/" + Recte.MOD_ID + "/" + path;
        BufferedImage image;
        try (InputStream in = SplashRenderer.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalArgumentException("Texture not found on the classpath: " + resource);
            }
            image = ImageIO.read(in);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read texture " + resource, e);
        }
        LoadedTexture texture = new LoadedTexture(GL11.glGenTextures(), image.getWidth(), image.getHeight());
        textures.add(texture);
        flush();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture.id);
        upload(pixels(image), texture.width, texture.height, ALL_MIP_LEVELS);
        return texture;
    }

    /** Deletes every texture this renderer made, with the context they were made in current. */
    public void release() {
        for (LoadedTexture texture : textures) {
            GL11.glDeleteTextures(texture.id);
        }
        textures.clear();
        deletePageTextures();
    }

    @Override
    protected void beginColored() {
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glBegin(GL11.GL_TRIANGLES);
    }

    @Override
    protected void beginTextured(int texture) {
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        GL11.glBegin(GL11.GL_TRIANGLES);
    }

    @Override
    protected void vertex(float x, float y, int argb) {
        GL11.glColor4ub((byte) (argb >> 16), (byte) (argb >> 8), (byte) argb, (byte) (argb >>> 24));
        GL11.glVertex2f(x, y);
    }

    @Override
    protected void vertex(float x, float y, float u, float v, int argb) {
        GL11.glColor4ub((byte) (argb >> 16), (byte) (argb >> 8), (byte) argb, (byte) (argb >>> 24));
        GL11.glTexCoord2f(u, v);
        GL11.glVertex2f(x, y);
    }

    @Override
    protected void endBatch() {
        GL11.glEnd();
    }

    @Override
    protected void bindTexture(int texture) {
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
    }

    @Override
    protected int textureId(Texture texture) {
        return ((LoadedTexture) texture).id;
    }

    private static final class LoadedTexture implements Texture {
        final int id;
        final int width;
        final int height;

        LoadedTexture(int id, int width, int height) {
            this.id = id;
            this.width = width;
            this.height = height;
        }

        @Override
        public int width() {
            return width;
        }

        @Override
        public int height() {
            return height;
        }
    }
}
