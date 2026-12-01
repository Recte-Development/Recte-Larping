package cc.recte.module.impl.cosmetic;

/** A pet's surface: how a shaded quad color changes with the angle between its normal and the camera. */
public enum PetFinish {
    SCALES("Scales", 0xFF638D7C),
    OBSIDIAN("Obsidian", 0xFF343249),
    GOLD("Gold", 0xFFDDB55E),
    GLASS("Glass", 0xFFB2DFED),
    ENERGY("Energy", 0xFFAE7FFF),
    CRYSTAL("Crystal", 0xFF9CDDE9),
    WISP("Wisp", 0xFFE0E8EB),
    SILK("Silk", 0xFFBCAAD6),
    /** What Realism draws every pet with. */
    MATTE("Matte", 0xFFB2DFED);

    private final String label;
    private final int natural;

    PetFinish(String label, int natural) {
        this.label = label;
        this.natural = natural;
    }

    public String label() {
        return label;
    }

    public static PetFinish byLabel(String label) {
        for (PetFinish finish : values()) {
            if (finish.label.equals(label)) {
                return finish;
            }
        }
        throw new IllegalArgumentException("No pet finish " + label);
    }

    /** The finish's own palette, for "natural colours". */
    public int natural() {
        return natural;
    }

    /** The base color as this finish tints it before shading. */
    public int tint(int base) {
        switch (this) {
            case GOLD:
                return Argb.mix(base, 0xFFFFD078, 0.4f);
            case OBSIDIAN:
                return Argb.mix(base, 0xFF10111D, 0.65f);
            case CRYSTAL:
                return Argb.mix(base, 0xFFE6F9FF, 0.25f);
            case SILK:
                return Argb.mix(base, 0xFFEEE0F8, 0.18f);
            default:
                return base;
        }
    }

    /**
     * The shaded color c of a quad whose unshaded color is given, for its world normal n and ndv = |n . view|; L is
     * the light direction, which Gold reflects.
     */
    int color(int c, int unshaded, double nx, double ny, double nz, double ndv, double lx, double ly, double lz) {
        double alpha = (c >>> 24) / 255.0;
        switch (this) {
            case GLASS:
                return mulAlpha(Argb.mix(c, 0xFFFFFFFF, (float) (0.18 * Math.pow(1 - ndv, 3))),
                        0.32 + 0.68 * Math.pow(1 - ndv, 2));
            case CRYSTAL:
                return Argb.mix(c, withAlpha(0xFFFFFFFF, alpha), (float) (0.35 * Math.pow(1 - ndv, 4)));
            case GOLD:
                double reflected = Math.max(0, nx * lx + ny * ly + nz * lz);
                return Argb.mix(c, withAlpha(0xFFFFEDB5, alpha), (float) (0.65 * Math.pow(reflected, 16)));
            case OBSIDIAN:
                return Argb.mix(c, withAlpha(0xFF9096B5, alpha), (float) (0.3 * Math.pow(ndv, 28)));
            case SILK:
                return Argb.mix(c, withAlpha(0xFFFFE8FB, alpha), (float) (0.3 * Math.pow(1 - ndv, 2)));
            case ENERGY:
                // Starts from the unshaded color: energy ignores the light.
                return Argb.mix(unshaded, withAlpha(0xFFFFFFFF, (unshaded >>> 24) / 255.0),
                        (float) (0.16 + 0.2 * Math.pow(1 - ndv, 2)));
            default:
                return c;
        }
    }

    /** Replaces the alpha with a in 0..1, truncating as the reference does. */
    static int withAlpha(int color, double alpha) {
        return Argb.withAlpha(color, (int) (Math.max(0, Math.min(1, alpha)) * 255));
    }

    public static int mulAlpha(int color, double factor) {
        return withAlpha(color, (color >>> 24) / 255.0 * factor);
    }
}
