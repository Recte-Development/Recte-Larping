package cc.recte.fabric.mixin.module.cosmetic;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.SkinTextureDownloader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(SkinTextureDownloader.class)
public interface SkinTextureDownloaderAccessor {
    /**
     * Vanilla's fix-up of a downloaded skin: a 64x32 skin comes back as a new 64x64 image, closing the one given, and
     * the alpha of the opaque parts is forced. The source only names the skin in the error for a wrong size.
     */
    @Invoker("processLegacySkin")
    static NativeImage recte$cosmetics$processLegacySkin(NativeImage image, String source) {
        throw new AssertionError();
    }
}
