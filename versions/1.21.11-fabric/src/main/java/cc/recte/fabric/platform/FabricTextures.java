package cc.recte.fabric.platform;

import cc.recte.Recte;
import cc.recte.platform.Texture;
import cc.recte.platform.Textures;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;

/** Loads {@code assets/recte/<path>} from the resource manager once, into the texture manager as {@code recte:<path>}. */
final class FabricTextures implements Textures {
    private final Map<String, FabricTexture> loaded = new HashMap<>();

    @Override
    public Texture get(String path) {
        return loaded.computeIfAbsent(path, FabricTextures::load);
    }

    private static FabricTexture load(String path) {
        Minecraft minecraft = Minecraft.getInstance();
        Identifier id = Identifier.tryBuild(Recte.MOD_ID, path);
        Resource resource = id == null ? null : minecraft.getResourceManager().getResource(id).orElse(null);
        if (resource == null) {
            throw new IllegalArgumentException("No texture at assets/recte/" + path);
        }
        try (InputStream in = resource.open(); NativeImage image = NativeImage.read(NativeImage.Format.RGBA, in)) {
            FabricTexture texture = new FabricTexture(id, image);
            minecraft.getTextureManager().register(id, texture);
            return texture;
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read texture assets/recte/" + path, e);
        }
    }
}
