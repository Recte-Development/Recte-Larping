package cc.recte.platform;

public interface Textures {
    /**
     * Loads {@code assets/recte/<path>} (for example "textures/logo.png") on first use and caches it.
     * Throws {@link IllegalArgumentException} naming the path if it does not exist.
     */
    Texture get(String path);
}
