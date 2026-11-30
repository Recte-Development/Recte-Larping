package cc.recte.forge.platform;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.ResourceLocation;

import java.awt.image.BufferedImage;
import java.io.IOException;

/** An image under {@code assets/recte}, reloaded by the TextureManager with the other resources. */
final class TextureAsset extends AbstractTexture implements GlTexture {
    private final ResourceLocation location;
    private int width;
    private int height;

    TextureAsset(ResourceLocation location) {
        this.location = location;
    }

    @Override
    public void loadTexture(IResourceManager resourceManager) throws IOException {
        deleteGlTexture();
        BufferedImage image;
        try (IResource resource = resourceManager.getResource(location)) {
            image = TextureUtil.readBufferedImage(resource.getInputStream());
        }
        width = image.getWidth();
        height = image.getHeight();
        GlStateManager.bindTexture(getGlTextureId());
        GlRenderer.upload(GlRenderer.pixels(image), width, height, GlRenderer.ALL_MIP_LEVELS);
    }

    @Override
    public int glId() {
        return getGlTextureId();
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
