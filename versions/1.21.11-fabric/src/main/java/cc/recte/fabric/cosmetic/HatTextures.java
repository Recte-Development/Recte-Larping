package cc.recte.fabric.cosmetic;

import cc.recte.Recte;
import cc.recte.module.impl.Hats;
import cc.recte.module.impl.cosmetic.CosmeticBlend;
import cc.recte.module.impl.cosmetic.HatsFrame;
import cc.recte.module.impl.cosmetic.HornStyle;
import cc.recte.module.impl.cosmetic.ImportedFile;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Textures and render types for the textured hats: shipped ones by id, imported ones read once from the user's
 * files into dynamic textures, and the horns' texture recolored per style whenever its colors change.
 */
final class HatTextures {
    private static final Logger LOGGER = LogManager.getLogger(HatTextures.class);
    private static final Map<String, Identifier> IMPORTED = new HashMap<String, Identifier>();
    private static final Set<String> FAILED = new HashSet<String>();
    private static final Map<Identifier, RenderType> OPAQUE = new HashMap<Identifier, RenderType>();
    private static final Map<Identifier, RenderType> GLOWING = new HashMap<Identifier, RenderType>();
    private static final Map<HornStyle, DynamicTexture> HORNS = new EnumMap<HornStyle, DynamicTexture>(HornStyle.class);
    private static final Map<HornStyle, int[]> HORN_COLORS = new EnumMap<HornStyle, int[]>(HornStyle.class);
    private static int[] hornPixels;
    private static int hornWidth;

    private HatTextures() {
    }

    /** The part's render type, or null while its texture is missing or failed to load. */
    static RenderType type(Hats hats, HatsFrame.Textured part) {
        Identifier id = part.horns != null ? horns(hats, part) : part.imported ? imported(hats, part.texture)
                : Identifier.fromNamespaceAndPath(Recte.MOD_ID, part.texture);
        if (id == null) {
            return null;
        }
        Map<Identifier, RenderType> types = part.additive ? GLOWING : OPAQUE;
        RenderType type = types.get(id);
        if (type == null) {
            String name = id.getPath().replace('/', '_').replace('.', '_');
            type = part.additive ? CosmeticRenderTypes.sprites("glow_" + name, id, CosmeticBlend.ADDITIVE)
                    : CosmeticRenderTypes.textured(name, id);
            types.put(id, type);
        }
        return type;
    }

    /** An imported texture registered under recte:imported/path, or null while absent or after it failed. */
    static Identifier imported(Hats hats, String path) {
        Identifier id = IMPORTED.get(path);
        if (id != null || FAILED.contains(path)) {
            return id;
        }
        ImportedFile file = hats.importedFile(path);
        if (!file.isPresent()) {
            return null;
        }
        NativeImage image = read(hats, file, path);
        if (image == null) {
            return null;
        }
        id = Identifier.fromNamespaceAndPath(Recte.MOD_ID, "imported/" + path.toLowerCase(Locale.ROOT));
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "Recte " + path, image));
        IMPORTED.put(path, id);
        return id;
    }

    /** The horns texture recolored for the part's style; recolored again when the colors change. */
    private static Identifier horns(Hats hats, HatsFrame.Textured part) {
        if (hornPixels == null) {
            if (FAILED.contains(HornStyle.TEXTURE_PATH)) {
                return null;
            }
            NativeImage source = read(hats, hats.importedFile(HornStyle.TEXTURE_PATH), HornStyle.TEXTURE_PATH);
            if (source == null) {
                return null;
            }
            hornWidth = source.getWidth();
            hornPixels = new int[hornWidth * source.getHeight()];
            for (int y = 0; y < source.getHeight(); y++) {
                for (int x = 0; x < hornWidth; x++) {
                    hornPixels[y * hornWidth + x] = source.getPixel(x, y);
                }
            }
            source.close();
        }
        HornStyle style = part.horns;
        Identifier id = Identifier.fromNamespaceAndPath(Recte.MOD_ID,
                "imported/hats/horns_" + style.name().toLowerCase(Locale.ROOT));
        DynamicTexture texture = HORNS.get(style);
        int[] colors = {part.hornColor, part.fireColor, part.coreColor};
        if (texture == null) {
            int height = hornPixels.length / hornWidth;
            texture = new DynamicTexture(() -> "Recte " + style.shown(), hornWidth, height, false);
            Minecraft.getInstance().getTextureManager().register(id, texture);
            HORNS.put(style, texture);
        } else if (Arrays.equals(colors, HORN_COLORS.get(style))) {
            return id;
        }
        int[] tinted = new int[hornPixels.length];
        HornStyle.recolor(hornPixels, tinted, colors[0], colors[1], colors[2]);
        NativeImage pixels = texture.getPixels();
        for (int i = 0; i < tinted.length; i++) {
            pixels.setPixel(i % hornWidth, i / hornWidth, tinted[i]);
        }
        texture.upload();
        HORN_COLORS.put(style, colors);
        return id;
    }

    private static NativeImage read(Hats hats, ImportedFile file, String path) {
        try {
            return NativeImage.read(NativeImage.Format.RGBA, new ByteArrayInputStream(file.read()));
        } catch (IOException | RuntimeException e) {
            FAILED.add(path);
            hats.textureFailed(path, String.valueOf(e.getMessage()));
            LOGGER.warn("Could not read {}; that hat stays hidden until restart", file.location(), e);
            return null;
        }
    }
}
