package cc.recte.forge.platform;

import cc.recte.platform.Texture;

/** A texture the renderers can bind. */
interface GlTexture extends Texture {
    /** The OpenGL texture name to bind now; it may change when resources reload. */
    int glId();
}
