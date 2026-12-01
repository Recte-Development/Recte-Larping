package cc.recte.fabric.cosmetic;

import cc.recte.Recte;
import cc.recte.fabric.mixin.module.cosmetic.SkinTextureDownloaderAccessor;
import cc.recte.module.impl.SkinChanger;
import cc.recte.module.impl.cosmetic.SkinTextures;
import cc.recte.platform.Services;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

/**
 * Skin Changer's texture: a DynamicTexture under a new id for every upload, so a lookup of an old id finds nothing
 * rather than a freed texture. This version's {@link SkinTextures}.
 */
public final class SkinUploads implements SkinTextures<NativeImage> {
    private ClientAsset.ResourceTexture shown;
    private int uploads;

    /** The skin to draw for the player: Skin Changer's choice for the local player, their own for anyone else. */
    public static PlayerSkin skinFor(AbstractClientPlayer player, PlayerSkin skin) {
        LocalPlayer self = Minecraft.getInstance().player;
        if (self == null || !self.getUUID().equals(player.getUUID())) {
            return skin;
        }
        SkinChanger changer = Recte.modules().get(SkinChanger.class);
        ClientAsset.ResourceTexture loaded = ((SkinUploads) Services.get(SkinTextures.class)).shown;
        SkinChanger.Body body = changer.body(loaded != null);
        if (body == SkinChanger.Body.UNCHANGED) {
            return skin;
        }
        ClientAsset.Texture texture = switch (body) {
            case LOADED -> loaded;
            case STEVE -> DefaultPlayerSkin.getDefaultSkin().body();
            default -> skin.body();
        };
        PlayerModelType model = changer.slimArms(body, skin.model() == PlayerModelType.SLIM)
                ? PlayerModelType.SLIM : PlayerModelType.WIDE;
        return new PlayerSkin(texture, skin.cape(), skin.elytra(), model, skin.secure());
    }

    @Override
    public NativeImage decode(byte[] png) throws IOException {
        return SkinTextureDownloaderAccessor.recte$cosmetics$processLegacySkin(NativeImage.read(png), "Skin Changer");
    }

    @Override
    public void show(NativeImage image) {
        Identifier id = Identifier.fromNamespaceAndPath(Recte.MOD_ID, "skin-changer/" + uploads++);
        TextureManager textures = Minecraft.getInstance().getTextureManager();
        try {
            textures.register(id, new DynamicTexture(id::toString, image));
        } catch (RuntimeException e) {
            image.close();
            throw e;
        }
        if (shown != null) {
            textures.release(shown.id());
        }
        shown = new ClientAsset.ResourceTexture(id, id);
    }

    @Override
    public void discard(NativeImage image) {
        image.close();
    }

    @Override
    public void clear() {
        if (shown != null) {
            Minecraft.getInstance().getTextureManager().release(shown.id());
            shown = null;
        }
    }

    @Override
    public void execute(Runnable task) {
        Minecraft.getInstance().execute(task);
    }
}
