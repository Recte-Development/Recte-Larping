package cc.recte.module.impl.cosmetic;

/**
 * The hats one player wears in one frame, in head-part space. Every hat sits on the head top on its own; selecting
 * several overlaps them. Immutable, so a version may draw it later in the frame.
 */
public final class HatsFrame {
    private final ConeSettings cone;
    private final float crownSize;
    private final float haloSize;
    private final float accessoryOpacity;
    private final HatMesh shakespeare;
    private final float shakespeareSize;
    private final float seconds;
    private final float light;

    /**
     * @param cone null without the cone
     * @param crownSize 0 without the crown, likewise the halo and shakespeare (a null mesh)
     * @param light 0..1, the world light at the wearer's eyes; only the crown's polish dims with it
     */
    public HatsFrame(ConeSettings cone, float crownSize, float haloSize, float accessoryOpacity, HatMesh shakespeare,
                     float shakespeareSize, float seconds, float light) {
        this.cone = cone;
        this.crownSize = crownSize;
        this.haloSize = haloSize;
        this.accessoryOpacity = accessoryOpacity;
        this.shakespeare = shakespeare;
        this.shakespeareSize = shakespeareSize;
        this.seconds = seconds;
        this.light = light;
    }

    /** Whether anything is drawn with that blend. */
    public boolean has(CosmeticBlend blend) {
        boolean accessory = crownSize > 0 || haloSize > 0;
        boolean opaque = accessoryOpacity >= 0.995f;
        switch (blend) {
            case SOLID:
                return accessory && opaque;
            case TRANSLUCENT:
                return cone != null || haloSize > 0 || accessory && !opaque;
            case ADDITIVE:
                return cone != null && cone.outline || haloSize > 0;
            default:
                throw new IllegalArgumentException(blend.name());
        }
    }

    /** Emits the untextured hats of one blend. The viewer is in head-part space, for view-dependent shading. */
    public void emit(CosmeticBlend blend, QuadSink sink, float[] viewer) {
        boolean opaque = accessoryOpacity >= 0.995f;
        switch (blend) {
            case SOLID:
            case TRANSLUCENT:
                if (opaque == (blend == CosmeticBlend.SOLID)) {
                    if (crownSize > 0) {
                        CrownHat.emit(sink, crownSize, accessoryOpacity, 0.28f + 0.72f * light, viewer);
                    }
                    if (haloSize > 0) {
                        HaloHat.torus(sink, haloSize, accessoryOpacity, 1);
                    }
                }
                if (blend == CosmeticBlend.TRANSLUCENT) {
                    if (cone != null) {
                        ConeHat.surface(sink, cone.radius, cone.height, cone.offset, cone.top, cone.rim);
                    }
                    if (haloSize > 0) {
                        HaloHat.sparkles(sink, haloSize, accessoryOpacity * HaloHat.pulse(seconds), seconds, viewer);
                    }
                }
                break;
            case ADDITIVE:
                if (cone != null && cone.outline) {
                    ConeHat.outline(sink, cone.radius, cone.offset, cone.rim);
                }
                if (haloSize > 0) {
                    HaloHat.band(sink, haloSize, accessoryOpacity * HaloHat.pulse(seconds), 1, seconds, viewer);
                    // In place of a bloom pass, a dim copy of the torus and a wider band.
                    HaloHat.torus(sink, haloSize, accessoryOpacity, HaloHat.GLOW_STRENGTH);
                    HaloHat.band(sink, haloSize, accessoryOpacity * HaloHat.GLOW_STRENGTH, HaloHat.GLOW_SPREAD, seconds,
                            viewer);
                }
                break;
            default:
                throw new IllegalArgumentException(blend.name());
        }
    }

    /** Whether a textured mesh hat is worn; see {@link #emitTextured}. */
    public boolean hasTextured() {
        return shakespeare != null;
    }

    /** The Shakespeare bust: opaque, textured, lighting baked into its colors, back faces culled. */
    public void emitTextured(QuadSink sink) {
        shakespeare.emit(sink, shakespeareSize);
    }

    /** The cone's shape and colors, which carry its opacity. */
    public static final class ConeSettings {
        final float radius;
        final float height;
        final float offset;
        final int top;
        final int rim;
        final boolean outline;

        public ConeSettings(float radius, float height, float offset, int top, int rim, boolean outline) {
            this.radius = radius;
            this.height = height;
            this.offset = offset;
            this.top = top;
            this.rim = rim;
            this.outline = outline;
        }
    }
}
