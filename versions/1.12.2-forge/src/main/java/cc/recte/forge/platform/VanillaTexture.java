package cc.recte.forge.platform;

import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.util.ResourceLocation;

/** A texture the TextureManager holds under a location, such as a player's skin or a GUI sheet. */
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

    /** Loads the texture on first use, as TextureManager.bindTexture does; a failed load leaves the missing texture. */
    @Override
    public int glId() {
        if (textureManager.getTexture(location) == null) {
            textureManager.loadTexture(location, new SimpleTexture(location));
        }
        return textureManager.getTexture(location).getGlTextureId();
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
