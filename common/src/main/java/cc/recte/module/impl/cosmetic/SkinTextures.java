package cc.recte.module.impl.cosmetic;

import java.io.IOException;

/**
 * The texture Skin Changer draws as the local player's skin, at most one at a time. Each version provides one through
 * {@link cc.recte.platform.Services}, and its skin hooks read the shown texture from it. Everything except
 * {@link #decode} and {@link #execute} runs on the client thread.
 *
 * @param <I> the version's decoded image
 */
public interface SkinTextures<I> {
    /**
     * Decodes PNG bytes that passed {@link SkinFiles#checkPng} and turns a legacy 64x32 skin into a 64x64 one, as
     * vanilla does with downloaded skins. Runs on Skin Changer's worker thread.
     */
    I decode(byte[] png) throws IOException;

    /**
     * Uploads the image and shows it from now on, then frees the texture shown before. The image is used up either
     * way; if the upload throws, the texture shown before stays.
     */
    void show(I image);

    /** Frees an image that will not be shown. */
    void discard(I image);

    /** Frees the shown texture, if there is one. */
    void clear();

    /** Runs the task on the client thread soon; callable from any thread. */
    void execute(Runnable task);
}
