package cc.recte.module.impl.misc;

/** A picture to show on a map. A new instance means new pixels, so versions upload it again. */
public final class MapArtPicture {
    private final int[] argb;

    public MapArtPicture(int[] argb) {
        this.argb = argb;
    }

    /** 128x128 row-major straight ARGB, shared: do not modify. */
    public int[] argb() {
        return argb;
    }
}
