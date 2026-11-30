package cc.recte.forge.mixin.module.guiworld;

import cc.recte.forge.guiworld.ChunkFade;
import net.minecraft.client.renderer.VboRenderList;
import net.minecraft.util.EnumWorldBlockLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** GUI Animation's chunk fade: what a layer's fading chunks changed in the blend state is undone after it. */
@Mixin(VboRenderList.class)
public abstract class VboRenderListMixin {
    @Inject(method = "renderChunkLayer", at = @At("HEAD"))
    private void recte$guiworld$startLayer(EnumWorldBlockLayer layer, CallbackInfo ci) {
        ChunkFade.startLayer(layer == EnumWorldBlockLayer.TRANSLUCENT);
    }

    @Inject(method = "renderChunkLayer", at = @At("RETURN"))
    private void recte$guiworld$endLayer(EnumWorldBlockLayer layer, CallbackInfo ci) {
        ChunkFade.endLayer();
    }
}
