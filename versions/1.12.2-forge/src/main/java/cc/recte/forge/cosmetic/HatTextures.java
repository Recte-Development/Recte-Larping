package cc.recte.forge.cosmetic;

import cc.recte.Recte;
import cc.recte.module.impl.Hats;
import cc.recte.module.impl.cosmetic.HatsFrame;
import cc.recte.module.impl.cosmetic.HornStyle;
import cc.recte.module.impl.cosmetic.ImportedFile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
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
 * Textures for the textured hats: shipped ones by location, imported ones read once from the user's files into
 * dynamic textures, and the horns' texture recolored per style whenever its colors change.
 */
final class HatTextures {
    private static final Logger LOGGER = LogManager.getLogger(HatTextures.class);
    private static final Map<String, ResourceLocation> IMPORTED = new HashMap<String, ResourceLocation>();
    private static final Set<String> FAILED = new HashSet<String>();
    private static final Map<HornStyle, DynamicTexture> HORNS = new EnumMap<HornStyle, DynamicTexture>(HornStyle.class);
    private static final Map<HornStyle, int[]> HORN_COLORS = new EnumMap<HornStyle, int[]>(HornStyle.class);
    private static int[] hornPixels;
    private static int hornWidth;
    private static int hornHeight;

    private HatTextures() {
    }

    /** The part's texture, or null while it is missing or failed to load. */
    static ResourceLocation location(Hats hats, HatsFrame.Textured part) {
        if (part.horns != null) {
            return horns(hats, part);
        }
        return part.imported ? imported(hats, part.texture) : new ResourceLocation(Recte.MOD_ID, part.texture);
    }

    /** An imported texture registered under recte:imported/path, or null while absent or after it failed. */
    static ResourceLocation imported(Hats hats, String path) {
        ResourceLocation location = IMPORTED.get(path);
        if (location != null || FAILED.contains(path)) {
            return location;
        }
        ImportedFile file = hats.importedFile(path);
        if (!file.isPresent()) {
            return null;
        }
        BufferedImage image = read(hats, file, path);
        if (image == null) {
            return null;
        }
        location = new ResourceLocation(Recte.MOD_ID, "imported/" + path.toLowerCase(Locale.ROOT));
        Minecraft.getMinecraft().getTextureManager().loadTexture(location, new DynamicTexture(image));
        IMPORTED.put(path, location);
        return location;
    }

    private static ResourceLocation horns(Hats hats, HatsFrame.Textured part) {
        if (hornPixels == null) {
            if (FAILED.contains(HornStyle.TEXTURE_PATH)) {
                return null;
            }
            BufferedImage source = read(hats, hats.importedFile(HornStyle.TEXTURE_PATH), HornStyle.TEXTURE_PATH);
            if (source == null) {
                return null;
            }
            hornWidth = source.getWidth();
            hornHeight = source.getHeight();
            hornPixels = source.getRGB(0, 0, hornWidth, hornHeight, null, 0, hornWidth);
        }
        HornStyle style = part.horns;
        ResourceLocation location = new ResourceLocation(Recte.MOD_ID,
                "imported/hats/horns_" + style.name().toLowerCase(Locale.ROOT));
        DynamicTexture texture = HORNS.get(style);
        int[] colors = {part.hornColor, part.fireColor, part.coreColor};
        if (texture == null) {
            texture = new DynamicTexture(hornWidth, hornHeight);
            Minecraft.getMinecraft().getTextureManager().loadTexture(location, texture);
            HORNS.put(style, texture);
        } else if (Arrays.equals(colors, HORN_COLORS.get(style))) {
            return location;
        }
        HornStyle.recolor(hornPixels, texture.getTextureData(), colors[0], colors[1], colors[2]);
        texture.updateDynamicTexture();
        HORN_COLORS.put(style, colors);
        return location;
    }

    private static BufferedImage read(Hats hats, ImportedFile file, String path) {
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(file.read()));
            if (image == null) {
                throw new IOException("not an image ImageIO can read");
            }
            return image;
        } catch (IOException | RuntimeException e) {
            FAILED.add(path);
            hats.textureFailed(path, String.valueOf(e.getMessage()));
            LOGGER.warn("Could not read {}; that hat stays hidden until restart", file.location(), e);
            return null;
        }
    }
}
