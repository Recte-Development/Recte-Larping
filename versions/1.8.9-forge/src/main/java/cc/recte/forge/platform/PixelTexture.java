package cc.recte.forge.platform;

import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.BufferUtils;

import java.nio.IntBuffer;

/** A texture made from pixels at run time, such as a user's image. It lives until {@link #delete}. */
final class PixelTexture implements GlTexture {
    private final int width;
    private final int height;
    private int id;

    PixelTexture(int width, int height, int[] argb) {
        this.width = width;
        this.height = height;
        id = GlStateManager.generateTexture();
        IntBuffer pixels = BufferUtils.createIntBuffer(argb.length);
        pixels.put(argb);
        pixels.flip();
        GlStateManager.bindTexture(id);
        GlRenderer.upload(pixels, width, height, GlRenderer.ALL_MIP_LEVELS);
    }

    void delete() {
        if (id == 0) {
            throw new IllegalStateException("Texture already released");
        }
        GlStateManager.deleteTexture(id);
        id = 0;
    }

    @Override
    public int glId() {
        if (id == 0) {
            throw new IllegalStateException("Texture drawn after it was released");
        }
        return id;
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
