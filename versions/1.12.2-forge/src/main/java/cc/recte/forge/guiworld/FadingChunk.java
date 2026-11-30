package cc.recte.forge.guiworld;

/** What the chunk mixin adds to {@code RenderChunk}. */
public interface FadingChunk {
    /** When the chunk first had blocks to draw at its position, as {@link ChunkFade#now}, or 0 before. */
    long recte$guiworld$shownSince();
}
