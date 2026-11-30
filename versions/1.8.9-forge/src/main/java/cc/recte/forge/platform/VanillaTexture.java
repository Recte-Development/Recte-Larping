package cc.recte.forge.platform;

import net.minecraft.client.renderer.texture.ITextureObject;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.util.ResourceLocation;

/** A texture the game's TextureManager loads and owns, such as a skin or a GUI sheet, of a size known up front. */
final class VanillaTexture implements GlTexture {
    private final TextureManager textureManager;
    private final ResourceLocation location;
    private final int width;
    private final int height;

    VanillaTexture(TextureManager textureManager, ResourceLocation location, int width, int height) {
        this.textureManager = textureManager;
        this.location = location;
        this.width = width;
        this.height = height;
    }

    /** Loads the texture the first time; a texture that fails to load shows the missing-texture checkerboard. */
    @Override
    public int glId() {
        ITextureObject texture = textureManager.getTexture(location);
        if (texture == null) {
            textureManager.loadTexture(location, new SimpleTexture(location));
            texture = textureManager.getTexture(location);
        }
        return texture.getGlTextureId();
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
