package cc.recte.module.impl.world;

/**
 * GLSL for Block Overlay's bloom at the reference client's default quality: the glow target, drawn at full size, is
 * blurred into a target at half its size and that one into a quarter size, and each of the two levels is added over
 * the scene at half the bloom intensity of 0.55. A blur is a horizontal pass into a target half its source's size
 * followed by a vertical pass at that size, each a 9-tap Gaussian read in 5 bilinear samples whose step is one
 * destination texel. The core dialect (1.21.11) pairs with vanilla's {@code core/screenquad} vertex shader, the
 * legacy one with {@link FullscreenQuad#LEGACY_VERTEX}; both sample {@code Source} with linear filtering.
 */
public final class BloomShaders {
    /** Width and height of the first blur level, as a fraction of the glow target's. */
    public static final int DOWNSAMPLE = 2;
    /** Blur levels, each half the size of the one before. */
    public static final int LEVELS = 2;
    private static final float LEVEL_STRENGTH = 0.55f / LEVELS;

    private static final String GAUSSIAN = String.join("\n",
            "    vec4 color = SAMPLE(texCoord) * 0.227027;",
            "    color += (SAMPLE(texCoord + stepUV * 1.384615) + SAMPLE(texCoord - stepUV * 1.384615)) * 0.316216;",
            "    color += (SAMPLE(texCoord + stepUV * 3.230769) + SAMPLE(texCoord - stepUV * 3.230769)) * 0.070270;",
            "");

    /** Into a target half the source's size, so one destination texel spans two source texels. */
    public static final String CORE_BLUR_HORIZONTAL = core(
            "    vec2 stepUV = vec2(2.0 / float(textureSize(Source, 0).x), 0.0);");
    /** Into a target the source's size. */
    public static final String CORE_BLUR_VERTICAL = core(
            "    vec2 stepUV = vec2(0.0, 1.0 / float(textureSize(Source, 0).y));");
    public static final String CORE_COMPOSITE = String.join("\n",
            "#version 330",
            "uniform sampler2D Source;",
            "in vec2 texCoord;",
            "out vec4 fragColor;",
            "void main() {",
            "    fragColor = vec4(texture(Source, texCoord).rgb * " + LEVEL_STRENGTH + ", 0.0);",
            "}",
            "");

    /** Both directions: {@code Step} is one destination texel along the blur axis, in source texture coordinates. */
    public static final String LEGACY_BLUR = String.join("\n",
            "#version 120",
            "uniform sampler2D Source;",
            "uniform vec2 Step;",
            "varying vec2 texCoord;",
            "#define SAMPLE(uv) texture2D(Source, uv)",
            "void main() {",
            "    vec2 stepUV = Step;",
            GAUSSIAN,
            "    gl_FragColor = color;",
            "}",
            "");
    public static final String LEGACY_COMPOSITE = String.join("\n",
            "#version 120",
            "uniform sampler2D Source;",
            "varying vec2 texCoord;",
            "void main() {",
            "    gl_FragColor = vec4(texture2D(Source, texCoord).rgb * " + LEVEL_STRENGTH + ", 0.0);",
            "}",
            "");

    private BloomShaders() {
    }

    private static String core(String step) {
        return String.join("\n",
                "#version 330",
                "uniform sampler2D Source;",
                "in vec2 texCoord;",
                "out vec4 fragColor;",
                "#define SAMPLE(uv) texture(Source, uv)",
                "void main() {",
                step,
                GAUSSIAN,
                "    fragColor = color;",
                "}",
                "");
    }
}
