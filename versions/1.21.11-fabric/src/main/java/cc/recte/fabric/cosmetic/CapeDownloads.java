package cc.recte.fabric.cosmetic;

import cc.recte.Recte;
import cc.recte.module.impl.Capes;
import cc.recte.module.impl.cosmetic.CapeCatalog;
import cc.recte.module.impl.cosmetic.CapeTextures;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.texture.SkinTextureDownloader;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;

import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Future;

/** The Capes module's cape for the local player, downloaded with Minecraft's skin downloader. */
public final class SelectedCape {
    private static Downloads downloads;

    private SelectedCape() {
    }

    /** The texture to show as the player's cape, or null to keep their own. */
    public static ClientAsset.Texture texture(AbstractClientPlayer player) {
        Capes capes = Recte.modules().get(Capes.class);
        LocalPlayer self = Minecraft.getInstance().player;
        if (!capes.isEnabled() || self == null || !self.getUUID().equals(player.getUUID())) {
            return null;
        }
        if (downloads == null) {
            downloads = new Downloads(Minecraft.getInstance(), Recte.platform().configDir().resolve("capes"));
        }
        return downloads.get(capes.selected());
    }

    private static final class Downloads extends CapeTextures<ClientAsset.Texture> {
        private final SkinTextureDownloader downloader;

        Downloads(Minecraft minecraft, Path cacheDir) {
            super(cacheDir);
            downloader = new SkinTextureDownloader(minecraft.getProxy(), minecraft.getTextureManager(), minecraft);
        }

        @Override
        protected Load<ClientAsset.Texture> start(CapeCatalog.Cape cape, Path cacheFile) {
            Identifier id = Identifier.fromNamespaceAndPath(Recte.MOD_ID, "capes/" + cape.hash());
            CompletableFuture<ClientAsset.Texture> future =
                    downloader.downloadAndRegisterSkin(id, cacheFile, cape.url(), false);
            return new Load<>() {
                @Override
                public ClientAsset.Texture texture() {
                    return future.state() == Future.State.SUCCESS ? future.resultNow() : null;
                }

                @Override
                public Throwable failure() {
                    return future.state() == Future.State.FAILED ? future.exceptionNow() : null;
                }
            };
        }
    }
}
