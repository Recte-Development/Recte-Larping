package cc.recte.module.impl.world;

/**
 * GLSL for the Motion Blur passes, in the core dialect (1.21.11, fragment shaders for vanilla's
 * {@code core/screenquad}) and the legacy GLSL 120 dialect (with {@link FullscreenQuad#LEGACY_VERTEX}). Every pass
 * reads {@code Depth} as it is right before the GUI: cleared before the hand was drawn, so depth below 1 is the hand,
 * which is never blurred. Parameters, filled by {@code MotionBlur.uniforms}:
 * <ul>
 *     <li>{@code Reproject}: rotation from the current view to the view when the shutter opened</li>
 *     <li>{@code Lens}: tan(fov / 2) times aspect, tan(fov / 2), longest streak as a fraction of the screen,
 *     sample count</li>
 *     <li>{@code Pixel}: 1 / width, 1 / height, history weight, 1 when the history is being seeded</li>
 * </ul>
 */
public final class MotionBlurShaders {
    private static final String STREAKS = String.join("\n",
            "bool hand(vec2 uv) {",
            "    return SAMPLE(Depth, uv).r < 1.0;",
            "}",
            "",
            "vec4 streaks() {",
            "    vec4 source = SAMPLE(Source, texCoord);",
            "    if (hand(texCoord)) {",
            "        return source;",
            "    }",
            "    vec2 ndc = texCoord * 2.0 - 1.0;",
            "    // Where this pixel's view ray pointed when the shutter opened, in that view's space.",
            "    vec3 past = mat3(Reproject) * vec3(ndc * Lens.xy, -1.0);",
            "    if (past.z > -1e-4) {",
            "        return source;",
            "    }",
            "    vec2 streak = (ndc - past.xy / -past.z / Lens.xy) * 0.5;",
            "    float span = length(streak);",
            "    if (span > Lens.z) {",
            "        streak *= Lens.z / span;",
            "    }",
            "    if (length(streak / Pixel.xy) < 1.0) {",
            "        return source;",
            "    }",
            "    // Interleaved gradient noise turns the banding of few samples into fine grain.",
            "    float jitter = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));",
            "    int count = int(Lens.w);",
            "    vec3 sum = vec3(0.0);",
            "    float total = 0.0;",
            "    for (int i = 0; i < count; i++) {",
            "        float t = (float(i) + jitter) / float(count) - 0.5;",
            "        vec2 uv = texCoord + streak * t;",
            "        if (hand(uv)) {",
            "            continue;",
            "        }",
            "        // A centred soft shutter: streaks fade out at both ends instead of stopping hard.",
            "        float weight = 1.0 - 2.0 * t * t;",
            "        sum += SAMPLE(Source, uv).rgb * weight;",
            "        total += weight;",
            "    }",
            "    return total > 0.0 ? vec4(sum / total, source.a) : source;",
            "}",
            "");

    private static final String ACCUMULATE = String.join("\n",
            "vec4 accumulate() {",
            "    // The hand never enters the history, except when the history is seeded from this frame.",
            "    if (SAMPLE(Depth, texCoord).r < 1.0 && Pixel.w < 0.5) {",
            "        return SAMPLE(History, texCoord);",
            "    }",
            "    return mix(SAMPLE(Source, texCoord), SAMPLE(History, texCoord), Pixel.z);",
            "}",
            "");

    private static final String CORE_HEADER = String.join("\n",
            "#version 330",
            "#define SAMPLE texture",
            "layout(std140) uniform MotionBlur {",
            "    mat4 Reproject;",
            "    vec4 Lens;",
            "    vec4 Pixel;",
            "};",
            "in vec2 texCoord;",
            "out vec4 fragColor;",
            "");

    private static final String LEGACY_HEADER = String.join("\n",
            "#version 120",
            "#define SAMPLE texture2D",
            "uniform mat4 Reproject;",
            "uniform vec4 Lens;",
            "uniform vec4 Pixel;",
            "varying vec2 texCoord;",
            "");

    /** Samplers {@code Source} (a copy of the frame) and {@code Depth}; uniform block {@code MotionBlur}. */
    public static final String CORE_STREAKS = CORE_HEADER
            + "uniform sampler2D Source;\nuniform sampler2D Depth;\n" + STREAKS
            + "void main() {\n    fragColor = streaks();\n}\n";

    /** Samplers {@code Source} (the frame), {@code History} and {@code Depth}; uniform block {@code MotionBlur}. */
    public static final String CORE_ACCUMULATE = CORE_HEADER
            + "uniform sampler2D Source;\nuniform sampler2D History;\nuniform sampler2D Depth;\n" + ACCUMULATE
            + "void main() {\n    fragColor = accumulate();\n}\n";

    /** Samplers {@code History} and {@code Depth}: shows the history around the hand. */
    public static final String CORE_PRESENT = String.join("\n",
            "#version 330",
            "uniform sampler2D History;",
            "uniform sampler2D Depth;",
            "in vec2 texCoord;",
            "out vec4 fragColor;",
            "void main() {",
            "    if (texture(Depth, texCoord).r < 1.0) {",
            "        discard;",
            "    }",
            "    fragColor = texture(History, texCoord);",
            "}",
            "");

    public static final String LEGACY_STREAKS = LEGACY_HEADER
            + "uniform sampler2D Source;\nuniform sampler2D Depth;\n" + STREAKS
            + "void main() {\n    gl_FragColor = streaks();\n}\n";

    public static final String LEGACY_ACCUMULATE = LEGACY_HEADER
            + "uniform sampler2D Source;\nuniform sampler2D History;\nuniform sampler2D Depth;\n" + ACCUMULATE
            + "void main() {\n    gl_FragColor = accumulate();\n}\n";

    public static final String LEGACY_PRESENT = String.join("\n",
            "#version 120",
            "uniform sampler2D History;",
            "uniform sampler2D Depth;",
            "varying vec2 texCoord;",
            "void main() {",
            "    if (texture2D(Depth, texCoord).r < 1.0) {",
            "        discard;",
            "    }",
            "    gl_FragColor = texture2D(History, texCoord);",
            "}",
            "");

    private MotionBlurShaders() {
    }
}
