package cc.recte.module.impl.cosmetic;

/**
 * The moving finish on a knife's blade, drawn in three layers over the same geometry: grey clouds tinted by the base
 * color and shaded by the baked bevel shading, then a two-color glow band and twinkling stars, both scrolling up the
 * blade. Every finish uses the same three Galaxy textures; only the colors change.
 */
public enum KnifeFinish {
    GALAXY("Galaxy", 0.36f, 0.16f, 0.78f, 1.0f, 0.25f, 0.78f, 0.2f, 0.82f, 1.0f),
    VIOLET("Violet", 0.42f, 0.14f, 0.8f, 0.85f, 0.2f, 0.95f, 0.55f, 0.4f, 1.0f),
    ROSE("Rose", 0.62f, 0.07f, 0.25f, 1.0f, 0.42f, 0.55f, 1.0f, 0.7f, 0.3f),
    ICE("Ice", 0.12f, 0.25f, 0.7f, 0.15f, 0.85f, 1.0f, 0.7f, 0.95f, 1.0f),
    STEEL("Steel", 0.28f, 0.31f, 0.36f, 0.62f, 0.68f, 0.78f, 0.92f, 0.95f, 1.0f);

    /** The textures of layers 0, 1 and 2, as named under the knives folder. */
    public static final String[] LAYERS = {"galaxy_clouds", "galaxy_glow", "galaxy_stars"};
    private static final float[] UV_SCALE = {1.3f, 1.0f, 1.9f};
    private static final float[] SCROLL_U = {0.011f, -0.017f, 0.007f};
    private static final float[] SCROLL_V = {-0.031f, -0.052f, -0.095f};

    private final String option;
    /** Base RGB, then glow colors A and B. */
    private final float[] palette;

    KnifeFinish(String option, float... palette) {
        this.option = option;
        this.palette = palette;
    }

    public String option() {
        return option;
    }

    /** Unknown values fall back to Galaxy. */
    public static KnifeFinish byOption(String option) {
        for (KnifeFinish finish : values()) {
            if (finish.option.equals(option)) {
                return finish;
            }
        }
        return GALAXY;
    }

    public static String[] options() {
        KnifeFinish[] finishes = values();
        String[] options = new String[finishes.length];
        for (int i = 0; i < finishes.length; i++) {
            options[i] = finishes[i].option;
        }
        return options;
    }

    /**
     * One layer over the part at game time {@code time} seconds. Layer 0 is opaque and lit; layers 1 and 2 are
     * blended and full bright, and carry their opacity in the vertex alpha.
     */
    void emitLayer(KnifeMesh.Part part, int layer, double time, int mirror, LitQuadSink sink) {
        float[] v = part.vertices;
        float[] uv = part.finishUv;
        float scale = UV_SCALE[layer];
        float scrollU = (float) (time * SCROLL_U[layer] % 1.0) + (layer == 1 ? 0.37f : 0);
        float scrollV = (float) (time * SCROLL_V[layer] % 1.0);
        float wave = (float) (time % 3600.0);
        for (int quad = 0; quad < v.length; quad += 32) {
            for (int k = 0; k < 4; k++) {
                int i = quad + KnifeMesh.corner(mirror, k) * 8;
                float u = uv[i / 4];
                float w = uv[i / 4 + 1];
                int color;
                if (layer == 0) {
                    float shade = 1.25f * (part.finishColor[i / 8] & 0xFF) / 255f;
                    color = pack(1, palette[0] * shade, palette[1] * shade, palette[2] * shade);
                } else if (layer == 1) {
                    float g = 0.5f + 0.5f * (float) Math.sin(w * 7 - wave * 1.3f);
                    color = pack(0.85f, palette[3] + (palette[6] - palette[3]) * g,
                            palette[4] + (palette[7] - palette[4]) * g, palette[5] + (palette[8] - palette[5]) * g);
                } else {
                    color = pack(0.75f + 0.25f * (float) Math.sin(w * 23 + u * 11 - wave * 3.1f), 1, 1, 1);
                }
                sink.vertex(mirror * v[i], v[i + 1], v[i + 2], u * scale + scrollU, w * scale + scrollV, color,
                        mirror * v[i + 5], v[i + 6], v[i + 7]);
            }
        }
    }

    static int pack(float a, float r, float g, float b) {
        return channel(a) << 24 | channel(r) << 16 | channel(g) << 8 | channel(b);
    }

    private static int channel(float value) {
        return Math.round(Math.max(0, Math.min(1, value)) * 255);
    }
}
