package cc.recte.forge.platform;

import cc.recte.Recte;
import cc.recte.platform.Texture;
import cc.recte.platform.Textures;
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
}
