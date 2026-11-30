package cc.recte.forge.platform;

import cc.recte.Recte;
import cc.recte.platform.Texture;
import cc.recte.platform.Textures;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.util.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

final class ForgeTextures implements Textures {
    private final TextureManager textureManager;
    private final Map<String, TextureAsset> loaded = new HashMap<String, TextureAsset>();

    ForgeTextures(TextureManager textureManager) {
        this.textureManager = textureManager;
    }

    @Override
    public Texture get(String path) {
        TextureAsset texture = loaded.get(path);
        if (texture == null) {
            ResourceLocation location = new ResourceLocation(Recte.MOD_ID, path);
            texture = new TextureAsset(location);
            // On failure the TextureManager logs the cause and keeps its missing-texture checkerboard instead.
            if (!textureManager.loadTexture(location, texture)) {
                throw new IllegalArgumentException("Cannot load texture assets/" + Recte.MOD_ID + "/" + path);
            }
            loaded.put(path, texture);
        }
        return texture;
    }

    @Override
    public Texture create(int width, int height, int[] argb) {
        if (width <= 0 || height <= 0 || argb.length != width * height) {
            throw new IllegalArgumentException("Need width x height pixels, got " + argb.length + " for " + width
                    + "x" + height);
        }
        int maxSize = Minecraft.getGLMaximumTextureSize();
        if (width > maxSize || height > maxSize) {
            throw new IllegalArgumentException("Texture of " + width + "x" + height + " exceeds the GPU's limit of "
                    + maxSize + " pixels a side");
        }
        return new PixelTexture(width, height, argb);
    }

    @Override
    public void release(Texture texture) {
        ((PixelTexture) texture).delete();
    }
}
