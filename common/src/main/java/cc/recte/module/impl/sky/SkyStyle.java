package cc.recte.module.impl.sky;

/**
 * The skies the Sky module offers, in its Style list's order. World styles are the reference client's CustomSky
 * (drawn on a cube around the camera), shader styles its Sky Shader (one full-screen pass, rays rebuilt from the
 * camera). Programs are paths under {@code assets/recte/sky/}.
 */
public enum SkyStyle {
    WORLD_NEBULA(Source.WORLD, "Nebula", "world/nebula", SkyLayout.NEBULA, SkyTexture.NEBULA_CLOUDS, false),
    WORLD_OCEAN(Source.WORLD, "Ocean", "world/caustics", SkyLayout.CAUSTICS, null, false),
    WORLD_ISRAEL_FLAG(Source.WORLD, "Israel Flag", "world/israel_flag", SkyLayout.FLAG, null, false),
    WATER(Source.SHADER, "Water", "shader/water", SkyLayout.SHADER, null, false),
    CAUSTIC(Source.SHADER, "Caustic", "shader/caustic", SkyLayout.SHADER, null, false),
    NEBULA(Source.SHADER, "Nebula", "shader/nebula", SkyLayout.SHADER, SkyTexture.NOISE, false),
    AURORA(Source.SHADER, "Aurora", "shader/aurora", SkyLayout.SHADER, null, false),
    STARFALL(Source.SHADER, "Starfall", "shader/starfall", SkyLayout.SHADER, null, false),
    BLACK_HOLE(Source.SHADER, "BlackHole", "shader/blackhole", SkyLayout.SHADER, null, false),
    PLASMA(Source.SHADER, "Plasma", "shader/plasma", SkyLayout.SHADER, null, false),
    VORONOI(Source.SHADER, "Voronoi", "shader/voronoi", SkyLayout.SHADER, null, false),
    CORE_CAUSTIC(Source.SHADER, "Core Caustic", "shader/core_caustic", SkyLayout.SHADER, null, true),
    CORE_NEBULA(Source.SHADER, "Core Nebula", "shader/core_nebula", SkyLayout.SHADER, SkyTexture.NOISE, true),
    SUNSET(Source.SHADER, "Sunset", "shader/sunset", SkyLayout.SHADER, SkyTexture.NOISE, true),
    THUNDERSTORM(Source.SHADER, "Thunderstorm", "shader/thunderstorm", SkyLayout.SHADER, null, true),
    VOLCANO(Source.SHADER, "Volcano", "shader/volcano", SkyLayout.SHADER, null, true),
    SANDSTORM(Source.SHADER, "Sandstorm", "shader/sandstorm", SkyLayout.SHADER, null, true),
    CHRISTMAS(Source.SHADER, "Christmas", "shader/christmas", SkyLayout.SHADER, null, true);

    private final Source source;
    private final String styleName;
    private final String option;
    private final String program;
    private final SkyLayout layout;
    private final SkyTexture texture;
    private final boolean core;

    SkyStyle(Source source, String styleName, String program, SkyLayout layout, SkyTexture texture, boolean core) {
        this.source = source;
        this.styleName = styleName;
        this.option = source.label + ": " + styleName;
        this.program = program;
        this.layout = layout;
        this.texture = texture;
        this.core = core;
    }

    public boolean isWorld() {
        return source == Source.WORLD;
    }

    /** The Style setting's stored value, the reference's "World: Nebula" or "Shader: Core Caustic". */
    public String option() {
        return option;
    }

    /** What the Style list shows: world styles carry the reference's "(Classic)" mark. */
    public String label() {
        return isWorld() ? styleName + " (Classic)" : styleName;
    }

    /** The program's path under {@code assets/recte/sky/}, without extension. */
    public String program() {
        return program;
    }

    public SkyLayout layout() {
        return layout;
    }

    /** The texture the GLSL 3.30 program samples, or null for none. */
    public SkyTexture texture() {
        return texture;
    }

    /** The reference's "core" shader styles keep their own look: they ignore Scale, Intensity and Alpha. */
    public boolean isCore() {
        return core;
    }

    public static SkyStyle byOption(String option) {
        for (SkyStyle style : values()) {
            if (style.option().equals(option)) {
                return style;
            }
        }
        throw new IllegalArgumentException("No sky style " + option);
    }

    private enum Source {
        WORLD("World"),
        SHADER("Shader");

        private final String label;

        Source(String label) {
            this.label = label;
        }
    }
}
