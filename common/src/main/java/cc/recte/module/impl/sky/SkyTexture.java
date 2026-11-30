package cc.recte.module.impl.sky;

/** Textures the sky programs sample, all with linear filtering. Paths are under {@code assets/recte/}. */
public enum SkyTexture {
    /** Cloud artwork for the world Nebula, sampled in mirrored triplanar charts, so clamped at its edges. */
    NEBULA_CLOUDS("NebulaClouds", "sky/nebula_clouds.png", false),
    /**
     * A 256 by 256 value-noise lattice: red is white noise and green is red shifted by (37, 17) texels, so one
     * bilinear fetch returns two neighboring z slices. It tiles.
     */
    NOISE("SkyNoise", "sky/noise.png", true);

    private final String sampler;
    private final String path;
    private final boolean repeats;

    SkyTexture(String sampler, String path, boolean repeats) {
        this.sampler = sampler;
        this.path = path;
        this.repeats = repeats;
    }

    /** The sampler uniform's name in the programs. */
    public String sampler() {
        return sampler;
    }

    public String path() {
        return path;
    }

    /** Whether it wraps around; otherwise it clamps to its edge texels. */
    public boolean repeats() {
        return repeats;
    }
}
