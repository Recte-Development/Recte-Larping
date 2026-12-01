package cc.recte.forge.mixin.module.guiworld;

import cc.recte.forge.guiworld.ChunkFade;
import cc.recte.forge.guiworld.FadingChunk;
import net.minecraft.client.renderer.chunk.CompiledChunk;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.util.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * GUI Animation's chunk fade: a render chunk notes when it first has blocks at its position. Render chunks are
 * reused as the player moves, so a new position starts over. Compiled chunks may arrive from a worker thread;
 * a stale read only delays the fade by a frame.
 */
@Mixin(RenderChunk.class)
public abstract class RenderChunkMixin implements FadingChunk {
    @Unique
    private long recte$guiworld$shownSince;

    @Override
    public long recte$guiworld$shownSince() {
        return recte$guiworld$shownSince;
    }

    @Inject(method = "setPosition", at = @At("HEAD"))
    private void recte$guiworld$moved(BlockPos position, CallbackInfo ci) {
        recte$guiworld$shownSince = 0;
    }

    @Inject(method = "setCompiledChunk", at = @At("TAIL"))
    private void recte$guiworld$compiled(CompiledChunk compiled, CallbackInfo ci) {
        if (recte$guiworld$shownSince == 0 && !compiled.isEmpty()) {
            recte$guiworld$shownSince = ChunkFade.now();
        }
    }
}
