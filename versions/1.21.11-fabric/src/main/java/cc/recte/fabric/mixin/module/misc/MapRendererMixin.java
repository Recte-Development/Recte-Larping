package cc.recte.fabric.mixin.module.misc;

import cc.recte.module.impl.MapArt;
import net.minecraft.client.renderer.MapRenderer;
import net.minecraft.client.renderer.state.MapRenderState;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Map Art: Hide Markers drops the decorations of maps that show a replacement picture. */
@Mixin(MapRenderer.class)
public abstract class MapRendererMixin {
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void recte$misc$hideMarkers(MapId mapId, MapItemSavedData data, MapRenderState state, CallbackInfo ci) {
        MapArt mapArt = MapArt.active();
        if (mapArt != null && mapArt.hidesMarkers(mapId.id())) {
            state.decorations.clear();
        }
    }
}
