package cc.recte.forge.mixin.module.misc;

import cc.recte.Recte;
import net.minecraft.client.gui.MapItemRenderer;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

/** Map Art: leaving a world deletes the replacement pictures along with the maps' own textures. */
@Mixin(MapItemRenderer.class)
public abstract class MapItemRendererMixin {
    @Shadow
    @Final
    private TextureManager textureManager;
    @Shadow
    @Final
    private Map<String, ?> loadedMaps;

    @Inject(method = "clearLoadedMaps", at = @At("HEAD"))
    private void recte$misc$deleteMapArt(CallbackInfo ci) {
        for (String mapName : loadedMaps.keySet()) {
            textureManager.deleteTexture(new ResourceLocation(Recte.MOD_ID, "mapart/" + mapName));
        }
    }
}
