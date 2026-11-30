package cc.recte.forge.cosmetic;

import cc.recte.Recte;
import cc.recte.forge.mixin.module.cosmetic.ThreadDownloadImageDataAccessor;
import cc.recte.module.impl.Capes;
import cc.recte.module.impl.cosmetic.CapeCatalog;
import cc.recte.module.impl.cosmetic.CapeTextures;
import cc.recte.platform.Services;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.IImageBuffer;
import net.minecraft.client.renderer.ThreadDownloadImageData;
import net.minecraft.util.ResourceLocation;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;

/** The Capes module's capes, downloaded with Minecraft's texture downloader. This version's {@link CapeTextures}. */
public final class CapeDownloads extends CapeTextures<ResourceLocation> {
    /** The texture to show as the player's cape, or null to keep their own. */
    public static ResourceLocation capeFor(AbstractClientPlayer player) {
        Capes capes = Recte.modules().get(Capes.class);
        EntityPlayerSP self = Minecraft.getMinecraft().thePlayer;
        if (!capes.isEnabled() || self == null || !self.getUniqueID().equals(player.getUniqueID())) {
            return null;
        }
        return ((CapeDownloads) Services.get(CapeTextures.class)).get(capes.selected());
    }

    @Override
    protected Load<ResourceLocation> start(CapeCatalog.Cape cape, Path cacheFile) {
        ResourceLocation location = new ResourceLocation(Recte.MOD_ID, "capes/" + cape.hash());
        Download load = new Download(location, cape.url());
        load.downloader = new ThreadDownloadImageData(cacheFile.toFile(), cape.url(), null, load);
        Minecraft.getMinecraft().getTextureManager().loadTexture(location, load.downloader);
        return load;
    }

    /**
     * The downloader calls back once it has read the bytes, passing null when they did not decode. A request that
     * fails just ends its thread, so a finished thread without an image is a failure.
     */
    private static final class Download implements IImageBuffer, Load<ResourceLocation> {
        private final ResourceLocation location;
        private final String url;
        private ThreadDownloadImageData downloader;
        private volatile boolean decodeFailed;
        private volatile boolean available;

        Download(ResourceLocation location, String url) {
            this.location = location;
            this.url = url;
        }

        @Override
        public BufferedImage parseUserSkin(BufferedImage image) {
            if (image == null) {
                decodeFailed = true;
            }
            return image;
        }

        @Override
        public void skinAvailable() {
            if (!decodeFailed) {
                available = true;
            }
        }

        @Override
        public ResourceLocation texture() {
            return available ? location : null;
        }

        @Override
        public Throwable failure() {
            if (decodeFailed) {
                return new IOException(url + " did not decode as an image");
            }
            Thread thread = ((ThreadDownloadImageDataAccessor) downloader).recte$cosmetics$imageThread();
            // Read the thread first: once it is seen dead, everything it wrote is visible.
            if (thread != null && !thread.isAlive() && !available) {
                return new IOException("Downloading " + url + " ended without an image");
            }
            return null;
        }
    }
}
