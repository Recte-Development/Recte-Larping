package cc.recte.module.impl.lyrics;

/**
 * What the lyrics modules ask the running Minecraft version outside its world pass. Each version names its
 * implementation in {@code META-INF/services}, found through {@link cc.recte.platform.Services}.
 */
public interface LyricsHost {
    /** True while the chat screen is open, where an idle Island Lyrics pill shows a sample line to place it by. */
    boolean isChatOpen();
}
