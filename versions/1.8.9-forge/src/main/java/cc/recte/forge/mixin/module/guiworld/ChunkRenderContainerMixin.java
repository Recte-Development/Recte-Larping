package cc.recte.forge.mixin.module.guiworld;

import cc.recte.forge.guiworld.ChunkFade;
import cc.recte.forge.guiworld.FadingChunk;
import net.minecraft.client.renderer.ChunkRenderContainer;
import net.minecraft.client.renderer.chunk.RenderChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** GUI Animation's chunk fade: each chunk sets how much of it shows, right before it is drawn. */
@Mixin(ChunkRenderContainer.class)
public abstract class ChunkRenderContainerMixin {
    @Inject(method = "preRenderChunk", at = @At("TAIL"))
    private void recte$guiworld$fade(RenderChunk chunk, CallbackInfo ci) {
        ChunkFade.beforeChunk(((FadingChunk) chunk).recte$guiworld$shownSince());
    }
}
