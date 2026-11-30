package cc.recte.fabric.mixin.module.misc;

import cc.recte.Recte;
import cc.recte.module.impl.MapArt;
import cc.recte.module.impl.misc.MapArtImage;
import cc.recte.module.impl.misc.MapArtPicture;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.resources.MapTextureManager;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/** Map Art: hands out the texture of a map's replacement picture in place of the map's own. */
@Mixin(MapTextureManager.class)
public abstract class MapTextureManagerMixin {
    @Unique
    private static int[] recte$misc$palette;

    @Shadow
    @Final
    TextureManager textureManager;
    @Unique
    private final Map<Integer, DynamicTexture> recte$misc$textures = new HashMap<Integer, DynamicTexture>();
    @Unique
    private final Map<Integer, MapArtPicture> recte$misc$uploaded = new HashMap<Integer, MapArtPicture>();

    @Inject(method = "prepareMapTexture", at = @At("HEAD"), cancellable = true)
    private void recte$misc$replaceTexture(MapId mapId, MapItemSavedData data, CallbackInfoReturnable<Identifier> cir) {
        MapArt mapArt = MapArt.active();
        if (mapArt == null) {
            return;
        }
        int id = mapId.id();
        MapArtPicture picture = mapArt.picture(id, recte$misc$palette());
        if (picture == null) {
            return;
        }
        Identifier location = Identifier.fromNamespaceAndPath(Recte.MOD_ID, "mapart/" + id);
        DynamicTexture texture = recte$misc$textures.get(id);
        if (texture == null) {
            texture = new DynamicTexture(() -> "Recte map art " + id, MapArtImage.SIZE, MapArtImage.SIZE, false);
            textureManager.register(location, texture);
            recte$misc$textures.put(id, texture);
        }
        if (recte$misc$uploaded.get(id) != picture) {
            NativeImage pixels = texture.getPixels();
            int[] argb = picture.argb();
            for (int y = 0; y < MapArtImage.SIZE; y++) {
                for (int x = 0; x < MapArtImage.SIZE; x++) {
                    pixels.setPixel(x, y, argb[y * MapArtImage.SIZE + x]);
                }
            }
            texture.upload();
            recte$misc$uploaded.put(id, picture);
        }
        cir.setReturnValue(location);
    }

    /** Leaving a world drops every map texture; ours go with them. */
    @Inject(method = "resetData", at = @At("HEAD"))
    private void recte$misc$releaseTextures(CallbackInfo ci) {
        for (Integer id : recte$misc$textures.keySet()) {
            textureManager.release(Identifier.fromNamespaceAndPath(Recte.MOD_ID, "mapart/" + id));
        }
        recte$misc$textures.clear();
        recte$misc$uploaded.clear();
    }

    /** The colors a map can show: every map color at the three brightnesses maps draw terrain with. */
    @Unique
    private static int[] recte$misc$palette() {
        if (recte$misc$palette == null) {
            int[] colors = new int[63 * 3];
            int count = 0;
            for (int id = 1; id < 64; id++) {
                MapColor color = MapColor.byId(id);
                if (color == null || color == MapColor.NONE || color.id != id) {
                    continue;
                }
                for (int brightness = 0; brightness < 3; brightness++) {
                    colors[count++] = MapColor.getColorFromPackedId(id * 4 + brightness);
                }
            }
            recte$misc$palette = Arrays.copyOf(colors, count);
        }
        return recte$misc$palette;
    }
}
