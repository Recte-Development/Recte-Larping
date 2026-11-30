package cc.recte.forge.mixin.module.misc;

import cc.recte.Recte;
import cc.recte.module.impl.MapArt;
import cc.recte.module.impl.misc.MapArtImage;
import cc.recte.module.impl.misc.MapArtPicture;
import net.minecraft.block.material.MapColor;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.storage.MapData;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Arrays;

/**
 * Map Art: one map's renderer binds the replacement picture instead of the map's own texture, and with Hide
 * Markers stops before drawing the decorations.
 */
@Mixin(targets = "net.minecraft.client.gui.MapItemRenderer$Instance")
public abstract class MapItemRendererInstanceMixin {
    private static final String BIND = "Lnet/minecraft/client/renderer/texture/TextureManager;bindTexture(Lnet/minecraft/util/ResourceLocation;)V";

    @Unique
    private static int[] recte$misc$palette;

    @Shadow
    @Final
    private MapData mapData;
    @Unique
    private DynamicTexture recte$misc$texture;
    @Unique
    private MapArtPicture recte$misc$uploaded;

    @Redirect(method = "render", at = @At(value = "INVOKE", target = BIND, ordinal = 0))
    private void recte$misc$bindPicture(TextureManager textures, ResourceLocation mapTexture) {
        MapArt mapArt = MapArt.active();
        int mapId = recte$misc$mapId();
        MapArtPicture picture = mapArt == null || mapId < 0 ? null : mapArt.picture(mapId, recte$misc$palette());
        if (picture == null) {
            textures.bindTexture(mapTexture);
            return;
        }
        if (recte$misc$texture == null) {
            recte$misc$texture = new DynamicTexture(MapArtImage.SIZE, MapArtImage.SIZE);
            // Registered so that clearing the loaded maps deletes it too.
            textures.loadTexture(new ResourceLocation(Recte.MOD_ID, "mapart/" + mapData.mapName), recte$misc$texture);
        }
        if (recte$misc$uploaded != picture) {
            // The map is drawn with premultiplied blending.
            int[] pixels = MapArtImage.premultiplied(picture.argb());
            System.arraycopy(pixels, 0, recte$misc$texture.getTextureData(), 0, pixels.length);
            recte$misc$texture.updateDynamicTexture();
            recte$misc$uploaded = picture;
        }
        GlStateManager.bindTexture(recte$misc$texture.getGlTextureId());
    }

    @Inject(method = "render", at = @At(value = "INVOKE", target = BIND, ordinal = 1), cancellable = true)
    private void recte$misc$hideMarkers(boolean onlyFrameMarkers, CallbackInfo ci) {
        MapArt mapArt = MapArt.active();
        int mapId = recte$misc$mapId();
        if (mapArt != null && mapId >= 0 && mapArt.hidesMarkers(mapId)) {
            ci.cancel();
        }
    }

    /** The ID in the data's name, map_&lt;id&gt;, or -1 for data some mod named otherwise. */
    @Unique
    private int recte$misc$mapId() {
        String name = mapData.mapName;
        if (!name.startsWith("map_")) {
            return -1;
        }
        try {
            return Integer.parseInt(name.substring(4));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** The colors a map can show: every map color at the three brightnesses maps draw terrain with. */
    @Unique
    private static int[] recte$misc$palette() {
        if (recte$misc$palette == null) {
            int[] colors = new int[MapColor.mapColorArray.length * 3];
            int count = 0;
            for (int id = 1; id < MapColor.mapColorArray.length; id++) {
                MapColor color = MapColor.mapColorArray[id];
                if (color == null || color.colorIndex != id) {
                    continue;
                }
                for (int brightness = 0; brightness < 3; brightness++) {
                    colors[count++] = color.getMapColor(brightness);
                }
            }
            recte$misc$palette = Arrays.copyOf(colors, count);
        }
        return recte$misc$palette;
    }
}
