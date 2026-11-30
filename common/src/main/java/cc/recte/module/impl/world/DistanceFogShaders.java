package cc.recte.module.impl.world;

/**
 * GLSL for the Fog module's full-screen pass, in the core dialect (1.21.11, a fragment shader for vanilla's
 * {@code core/screenquad} vertex shader) and the legacy GLSL 120 dialect. Both read the depth buffer with standard
 * depth (cleared to 1) and take the same parameters, filled by {@code Fog.passParameters}:
 * <ul>
 *     <li>{@code InverseViewProjection}: NDC to world position relative to the camera</li>
 *     <li>{@code Camera}: camera height above sea level, 1 / fog height, translucent step flag, unused</li>
 *     <li>{@code Range}: start distance, end distance, density, sine of the sky band height</li>
 *     <li>{@code Tint}: fog color, sun glow</li>
 *     <li>{@code Sun}: direction toward the sun, how visible it is</li>
 * </ul>
 * The output is the fog color with the fog amount as alpha, for straight alpha blending over the scene.
 */
public final class DistanceFogShaders {
    private static final String FOG = String.join("\n",
            "vec3 eyeRelative(vec2 uv, float depth) {",
            "    vec4 world = InverseViewProjection * vec4(uv * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);",
            "    return world.xyz / world.w;",
            "}",
            "",
            "// Mean density along a ray between two heights above sea level: 1 below sea level and exp(-h / height)",
            "// above it, so high ground rises out of the fog while valleys and the sea stay hazy.",
            "float meanDensity(float from, float to) {",
            "    float low = min(from, to);",
            "    float high = max(from, to);",
            "    if (high <= 0.0) {",
            "        return 1.0;",
            "    }",
            "    float k = Camera.y;",
            "    float base = max(low, 0.0);",
            "    float rise = high - base;",
            "    float above = rise * k < 1e-3 ? exp(-k * base) : (exp(-k * base) - exp(-k * high)) / (k * rise);",
            "    float span = high - low;",
            "    float below = span > 1e-3 ? clamp(-low / span, 0.0, 1.0) : 0.0;",
            "    return mix(above, 1.0, below);",
            "}",
            "",
            "vec4 fog(vec2 uv, float depth, bool sky) {",
            "    vec3 ray = eyeRelative(uv, sky ? 0.5 : depth);",
            "    float travel = length(ray);",
            "    vec3 direction = ray / max(travel, 1e-4);",
            "    float amount;",
            "    if (sky) {",
            "        // Only a low band over the horizon; the sky above it stays clear.",
            "        amount = Range.w > 0.0 ? Range.z * (1.0 - smoothstep(0.0, Range.w, direction.y)) : 0.0;",
            "    } else {",
            "        float t = clamp((travel - Range.x) / max(Range.y - Range.x, 1.0), 0.0, 1.0);",
            "        // Eases in after the start distance and settles at full density by the end distance.",
            "        float ramp = (1.0 - exp(-3.0 * t * t)) / (1.0 - exp(-3.0));",
            "        amount = Range.z * ramp * meanDensity(Camera.x, Camera.x + ray.y);",
            "    }",
            "    float facing = max(dot(direction, Sun.xyz), 0.0);",
            "    float glow = clamp(Tint.a * Sun.w * (pow(facing, 6.0) * 0.55 + pow(facing, 48.0) * 0.45), 0.0, 1.0);",
            "    vec3 warm = min(Tint.rgb * vec3(1.45, 1.2, 0.9) + vec3(0.08, 0.05, 0.0), vec3(1.0));",
            "    // Interleaved gradient noise hides 8-bit banding in the wide, slow gradients.",
            "    float noise = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));",
            "    return vec4(mix(Tint.rgb, warm, glow), clamp(amount + (noise - 0.5) / 255.0, 0.0, 1.0));",
            "}",
            "");

    /**
     * Samplers {@code Depth} and {@code OpaqueDepth} (depth before translucent terrain), uniform block
     * {@code DistanceFog}. With the translucent step flag set it fogs only pixels whose depth changed since the
     * opaque copy, so translucent surfaces get the fog of their own distance.
     */
    public static final String CORE_FRAGMENT = String.join("\n",
            "#version 330",
            "uniform sampler2D Depth;",
            "uniform sampler2D OpaqueDepth;",
            "layout(std140) uniform DistanceFog {",
            "    mat4 InverseViewProjection;",
            "    vec4 Camera;",
            "    vec4 Range;",
            "    vec4 Tint;",
            "    vec4 Sun;",
            "};",
            "in vec2 texCoord;",
            "out vec4 fragColor;",
            FOG,
            "void main() {",
            "    float depth = texture(Depth, texCoord).r;",
            "    if (Camera.z > 0.5 && depth == texture(OpaqueDepth, texCoord).r) {",
            "        discard;",
            "    }",
            "    fragColor = fog(texCoord, depth, depth >= 1.0);",
            "}",
            "");

    /** Draws a quad with corners at (-1, -1) and (1, 1) given as vertex positions. */
    public static final String LEGACY_VERTEX = String.join("\n",
            "#version 120",
            "varying vec2 texCoord;",
            "void main() {",
            "    gl_Position = vec4(gl_Vertex.xy, 0.0, 1.0);",
            "    texCoord = gl_Vertex.xy * 0.5 + 0.5;",
            "}",
            "");

    /**
     * Samplers {@code Depth} and {@code SkyDepth} (depth right before terrain, after the sky and the clouds drawn
     * below the camera). Pixels nothing was drawn over since then count as sky, so those clouds keep only the band.
     */
    public static final String LEGACY_FRAGMENT = String.join("\n",
            "#version 120",
            "uniform sampler2D Depth;",
            "uniform sampler2D SkyDepth;",
            "uniform mat4 InverseViewProjection;",
            "uniform vec4 Camera;",
            "uniform vec4 Range;",
            "uniform vec4 Tint;",
            "uniform vec4 Sun;",
            "varying vec2 texCoord;",
            FOG,
            "void main() {",
            "    float depth = texture2D(Depth, texCoord).r;",
            "    gl_FragColor = fog(texCoord, depth, depth >= texture2D(SkyDepth, texCoord).r);",
            "}",
            "");

    private DistanceFogShaders() {
    }
}
