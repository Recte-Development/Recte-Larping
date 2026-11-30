package cc.recte.fabric.platform;

import cc.recte.platform.Texture;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.TextureFormat;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.MipmapGenerator;
import net.minecraft.client.renderer.texture.MipmapStrategy;
import net.minecraft.resources.Identifier;

/**
 * A GUI texture with a full mip chain and trilinear filtering, so art such as the 512 px logo stays smooth when
 * drawn at a fraction of its size.
 */
final class FabricTexture extends AbstractTexture implements Texture {
    private final Identifier id;
    private final int width;
    private final int height;

    /** Uploads the image; the caller still owns it. */
    FabricTexture(Identifier id, NativeImage image) {
        this.id = id;
        width = image.getWidth();
        height = image.getHeight();
        int maxLevel = 31 - Integer.numberOfLeadingZeros(Math.min(width, height));
        GpuDevice device = RenderSystem.getDevice();
        texture = device.createTexture(id::toString, GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
                TextureFormat.RGBA8, width, height, 1, maxLevel + 1);
        textureView = device.createTextureView(texture);
        sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR, true);
        NativeImage[] levels = MipmapGenerator.generateMipLevels(id, new NativeImage[] {image}, maxLevel,
                MipmapStrategy.MEAN, 0.0F);
        CommandEncoder encoder = device.createCommandEncoder();
        for (int level = 0; level <= maxLevel; level++) {
            NativeImage pixels = levels[level];
            encoder.writeToTexture(texture, pixels, level, 0, 0, 0, pixels.getWidth(), pixels.getHeight(), 0, 0);
            if (level > 0) {
                pixels.close();
            }
        }
    }

    /** Where the texture manager holds it. */
    Identifier id() {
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
