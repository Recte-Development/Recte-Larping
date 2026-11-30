package cc.recte.forge.mixin.module.cosmetic;

import net.minecraft.client.renderer.ThreadDownloadImageData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ThreadDownloadImageData.class)
public interface ThreadDownloadImageDataAccessor {
    /** Null until a download starts; a texture read from its cache file never gets one. */
    @Accessor("imageThread")
    Thread recte$cosmetics$imageThread();
}
