package cc.recte.module.impl.overlay;

import cc.recte.platform.Texture;
import cc.recte.platform.Textures;

import java.util.ArrayList;
import java.util.List;

/** Hands out textures for pixel arrays and remembers which were created and released. */
public final class RecordingTextures implements Textures {
    public final List<Created> created = new ArrayList<Created>();
    public final List<Texture> released = new ArrayList<Texture>();

    public static final class Created implements Texture {
        public final int width;
        public final int height;
        public final int[] pixels;

        Created(int width, int height, int[] pixels) {
            this.width = width;
            this.height = height;
            this.pixels = pixels;
        }

        @Override
        public int width() {
            return width;
        }

        @Override
        public int height() {
            return height;
        }
    }

    @Override
    public Texture get(String path) {
        throw new UnsupportedOperationException("No assets in this test");
    }

    @Override
    public Texture create(int width, int height, int[] argb) {
        Created texture = new Created(width, height, argb.clone());
        created.add(texture);
        return texture;
    }

    @Override
    public void release(Texture texture) {
        released.add(texture);
    }
}
