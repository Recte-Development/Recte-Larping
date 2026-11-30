package cc.recte.forge.cosmetic;

import cc.recte.Recte;
import cc.recte.module.impl.SkinChanger;
import cc.recte.module.impl.cosmetic.SkinTextures;
import cc.recte.platform.Services;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.ImageBufferDownload;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.util.ResourceLocation;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;

/**
 * Skin Changer's texture: a DynamicTexture at one location that each upload takes over, freeing the texture it
 * replaces, so no entry is left behind in the texture manager (1.8.9's deleteTexture keeps one). This version's
 * {@link SkinTextures}.
 */
public final class SkinUploads implements SkinTextures<BufferedImage> {
    private static final ResourceLocation LOCATION = new ResourceLocation(Recte.MOD_ID, "skin-changer");
    private DynamicTexture shown;

    /** The skin texture to bind for the player: Skin Changer's choice for the local player, their own for anyone else. */
    public static ResourceLocation skinFor(AbstractClientPlayer player, ResourceLocation skin) {
        switch (bodyFor(Recte.modules().get(SkinChanger.class), player)) {
            case LOADED:
                return LOCATION;
            case STEVE:
                return DefaultPlayerSkin.getDefaultSkinLegacy();
            default:
                return skin;
        }
    }

    /** "slim" or "default": it picks the player's renderer, and so their arms in first and third person. */
    public static String skinTypeFor(AbstractClientPlayer player, String type) {
        SkinChanger changer = Recte.modules().get(SkinChanger.class);
        SkinChanger.Body body = bodyFor(changer, player);
        if (body == SkinChanger.Body.UNCHANGED) {
            return type;
        }
        return changer.slimArms(body, "slim".equals(type)) ? "slim" : "default";
    }

    private static SkinChanger.Body bodyFor(SkinChanger changer, AbstractClientPlayer player) {
        EntityPlayerSP self = Minecraft.getMinecraft().thePlayer;
        if (self == null || !self.getUniqueID().equals(player.getUniqueID())) {
            return SkinChanger.Body.UNCHANGED;
        }
        return changer.body(((SkinUploads) Services.get(SkinTextures.class)).shown != null);
    }

    /** Vanilla's ImageBufferDownload turns a 64x32 skin into a 64x64 one, as it does for downloaded skins. */
    @Override
    public BufferedImage decode(byte[] png) throws IOException {
        return new ImageBufferDownload().parseUserSkin(ImageIO.read(new ByteArrayInputStream(png)));
    }

    @Override
    public void show(BufferedImage image) {
        DynamicTexture texture = new DynamicTexture(image);
        Minecraft.getMinecraft().getTextureManager().loadTexture(LOCATION, texture);
        if (shown != null) {
            shown.deleteGlTexture();
        }
        shown = texture;
    }

    /** A BufferedImage holds no native memory. */
    @Override
    public void discard(BufferedImage image) {
    }

    @Override
    public void clear() {
        if (shown != null) {
            Minecraft.getMinecraft().getTextureManager().deleteTexture(LOCATION);
            shown = null;
        }
    }

    @Override
    public void execute(Runnable task) {
        Minecraft.getMinecraft().addScheduledTask(task);
    }
}
