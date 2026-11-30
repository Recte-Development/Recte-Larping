package cc.recte.platform;

public interface Textures {
    /**
     * Loads {@code assets/recte/<path>} (for example "textures/logo.png") on first use and caches it.
     * Throws {@link IllegalArgumentException} naming the path if it does not exist.
     */
    Texture get(String path);

    /**
     * A texture from row-major ARGB pixels (for example a user's image), drawn like any other. Call on the render
     * thread, and free it with {@link #release} when it is no longer drawn.
     */
    default Texture create(int width, int height, int[] argb) {
        throw new UnsupportedOperationException(getClass().getName() + " cannot create textures yet");
    }

    /** Frees a texture made by {@link #create}. */
    default void release(Texture texture) {
        throw new UnsupportedOperationException(getClass().getName() + " cannot release textures yet");
    }
}
