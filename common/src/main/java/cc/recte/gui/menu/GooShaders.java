package cc.recte.gui.menu;

/**
 * GLSL for the goo under menu labels, read from a label's {@link GooField}. One fragment body serves both
 * pipelines: 1.21.11 passes the per-label values as vertex attributes, the legacy versions as uniforms.
 */
public final class GooShaders {
    /**
     * Shapes and lights the goo at field texel {@code p}. Lengths are in field texels, the reference's unit being
     * UNIT of them; the inputs come in through the macros each header defines.
     */
    private static final String BODY = ""
            + "const float UNIT = 5.0;\n"
            + "const float FIELD_LOW = -2.0 * UNIT;\n"
            + "const float FIELD_HIGH = 14.0 * UNIT;\n"
            + "const float SWELL = 2.8 * UNIT;\n"
            + "const float SWELL_REACH = 36.0 * UNIT;\n"
            + "const float DROPLET = 4.6 * UNIT;\n"
            + "const float NECK = 5.0 * UNIT;\n"
            + "const float STRAND_LIMIT = 20.0 * UNIT;\n"
            + "const float WOBBLE = 0.32 * UNIT;\n"
            + "const float FLAT_DEPTH = 2.2 * UNIT;\n"
            + "const float HALO = 1.3 * UNIT;\n"
            + "const float SKIN = 0.3 * UNIT;\n"
            + "\n"
            + "float hash(vec2 cell) {\n"
            + "    vec2 p = fract(cell * vec2(123.34, 456.21));\n"
            + "    p += dot(p, p + 45.32);\n"
            + "    return fract(p.x * p.y);\n"
            + "}\n"
            + "\n"
            + "float valueNoise(vec2 p) {\n"
            + "    vec2 cell = floor(p);\n"
            + "    vec2 f = fract(p);\n"
            + "    vec2 w = f * f * (3.0 - 2.0 * f);\n"
            + "    float upper = mix(hash(cell), hash(cell + vec2(1.0, 0.0)), w.x);\n"
            + "    float lower = mix(hash(cell + vec2(0.0, 1.0)), hash(cell + vec2(1.0, 1.0)), w.x);\n"
            + "    return mix(upper, lower, w.y);\n"
            + "}\n"
            + "\n"
            // Past the field's edge the distance keeps growing with the distance to that edge.
            + "float letters(vec2 p) {\n"
            + "    vec2 size = FIELD_SIZE;\n"
            + "    vec2 inside = clamp(p, vec2(0.5), size - 0.5);\n"
            + "    vec4 encoded = SAMPLE(inside / size);\n"
            // Sixteen bits over red and green; each filters linearly, so their sum does too.
            + "    float fraction = encoded.r * (65280.0 / 65535.0) + encoded.g * (255.0 / 65535.0);\n"
            + "    return mix(FIELD_LOW, FIELD_HIGH, fraction) + length(p - inside);\n"
            + "}\n"
            + "\n"
            + "float smoothMin(float a, float b, float k) {\n"
            + "    float h = max(k - abs(a - b), 0.0) / k;\n"
            + "    return min(a, b) - h * h * k * 0.25;\n"
            + "}\n"
            + "\n"
            // Most beside the droplet, a thin coat once the pointer is on the label, 0.8 of it all over under
            // keyboard focus.
            + "float swelling(vec2 p) {\n"
            + "    float t = clamp(1.0 - length(p - DROP) / SWELL_REACH, 0.0, 1.0);\n"
            + "    float nearness = AMOUNTS.x;\n"
            + "    return SWELL * max(AMOUNTS.z * 0.8,\n"
            + "            nearness * mix(0.4 * nearness * nearness, 1.0, t * t * (3.0 - 2.0 * t)));\n"
            + "}\n"
            + "\n"
            // Negative inside. The droplet hangs from the letters by a strand reaching to strandEnd, strandWidth
            // thick at the droplet and half that in its middle.
            + "float goo(vec2 p, float swell, vec2 strandEnd, float strandWidth) {\n"
            + "    float shape = letters(p) - swell;\n"
            + "    float radius = DROPLET * AMOUNTS.y;\n"
            + "    if (radius > 0.0) {\n"
            + "        float k = NECK * (0.35 + 0.65 * AMOUNTS.y);\n"
            + "        float droplet = length(p - DROP) - radius;\n"
            + "        if (strandWidth > 0.0) {\n"
            + "            vec2 along = strandEnd - DROP;\n"
            + "            vec2 offset = p - DROP;\n"
            + "            float h = clamp(dot(offset, along) / max(dot(along, along), 0.0001), 0.0, 1.0);\n"
            + "            float strand = length(offset - along * h)\n"
            + "                    - strandWidth * mix(1.0, 0.5, 4.0 * h * (1.0 - h));\n"
            + "            droplet = smoothMin(droplet, strand, k * 0.5);\n"
            + "        }\n"
            + "        shape = smoothMin(shape, droplet, k);\n"
            + "    }\n"
            + "    float wobble = valueNoise(p / UNIT * 0.45 + vec2(CLOCK * 0.55, -CLOCK * 0.35)) - 0.5;\n"
            // Thin goo stays under the label's outline instead of rippling out of it.
            + "    return shape + wobble * 2.0 * WOBBLE * clamp(swell / UNIT, 0.0, 1.0);\n"
            + "}\n"
            + "\n"
            + "vec4 shade(vec2 p) {\n"
            // Texels per screen pixel, taken before any discard while the whole quad still runs.
            + "    float footprint = max(length(fwidth(p)) * 0.7071, 0.0001);\n"
            + "    float swell = swelling(p);\n"
            + "    float presence = clamp(swell / UNIT, 0.0, 1.0);\n"
            + "    if (presence <= 0.0) {\n"
            + "        discard;\n"
            + "    }\n"
            + "    vec2 strandEnd = DROP;\n"
            + "    float strandWidth = 0.0;\n"
            + "    float radius = DROPLET * AMOUNTS.y;\n"
            + "    if (radius > 0.0) {\n"
            + "        float reach = letters(DROP);\n"
            + "        vec2 slope = vec2(letters(DROP + vec2(1.0, 0.0)) - letters(DROP - vec2(1.0, 0.0)),\n"
            + "                letters(DROP + vec2(0.0, 1.0)) - letters(DROP - vec2(0.0, 1.0)));\n"
            + "        strandEnd = DROP - slope / max(length(slope), 0.0001) * max(reach, 0.0);\n"
            + "        strandWidth = radius * 0.42 * clamp(1.0 - max(reach - radius, 0.0) / STRAND_LIMIT, 0.0, 1.0);\n"
            + "    }\n"
            + "    float d = goo(p, swell, strandEnd, strandWidth);\n"
            + "    if (d > HALO * 4.0) {\n"
            + "        discard;\n"
            + "    }\n"
            // Central differences: on the ridges between letters the sides cancel and the surface reads level.
            + "    vec2 dx = vec2(1.5, 0.0);\n"
            + "    vec2 dy = vec2(0.0, 1.5);\n"
            + "    vec2 gradient = vec2(\n"
            + "            goo(p + dx, swelling(p + dx), strandEnd, strandWidth)\n"
            + "                    - goo(p - dx, swelling(p - dx), strandEnd, strandWidth),\n"
            + "            goo(p + dy, swelling(p + dy), strandEnd, strandWidth)\n"
            + "                    - goo(p - dy, swelling(p - dy), strandEnd, strandWidth)) / 3.0;\n"
            + "    vec2 outward = gradient / max(length(gradient), 1.0);\n"
            + "    float coverage = clamp(0.5 - d / footprint, 0.0, 1.0);\n"
            + "\n"
            // A rounded liquid body: steep at the rim, level FLAT_DEPTH inside it, lit from the upper left.
            + "    float depth = clamp(-d / FLAT_DEPTH, 0.0, 1.0);\n"
            + "    float rim = 1.0 - depth;\n"
            + "    vec3 normal = vec3(outward * rim, sqrt(max(1.0 - rim * rim, 0.0)));\n"
            + "    vec3 light = normalize(vec3(-0.45, -0.7, 0.8));\n"
            + "    float facing = max(dot(normal, normalize(light + vec3(0.0, 0.0, 1.0))), 0.0);\n"
            + "    float diffuse = max(dot(normal, light), 0.0);\n"
            + "    float specular = pow(facing, 40.0);\n"
            + "    float sheen = pow(facing, 8.0);\n"
            + "    float fresnel = pow(1.0 - normal.z, 2.5);\n"
            + "    float bounce = pow(max(dot(normal, normalize(vec3(0.55, 0.65, 0.5))), 0.0), 6.0);\n"
            + "\n"
            + "    vec3 accent = ACCENT.rgb;\n"
            + "    vec3 deep = accent * 0.22;\n"
            + "    vec3 bright = mix(accent, vec3(1.0), 0.45);\n"
            + "    vec3 color = mix(deep, accent, 0.25 + 0.75 * diffuse);\n"
            // Slow marbled streaks drift through the liquid.
            + "    vec2 q = p / UNIT;\n"
            + "    float marble = valueNoise(q * 0.22 + vec2(CLOCK * 0.12, CLOCK * 0.07)\n"
            + "            + valueNoise(q * 0.5 - CLOCK * 0.1) * 1.5);\n"
            + "    color = mix(color, bright, smoothstep(0.55, 0.85, marble) * 0.25 * depth);\n"
            + "    color = mix(color, bright, fresnel * 0.5);\n"
            + "    color += bright * (bounce * 0.18 + sheen * 0.14) + vec3(specular * 1.1);\n"
            // A darker skin on the very edge keeps the shape readable over light backgrounds.
            + "    color = mix(color, deep * 0.6, (1.0 - clamp(-d / SKIN, 0.0, 1.0)) * 0.45);\n"
            + "\n"
            // Clear in the middle like a gel, denser toward the rim, with a faint light just outside.
            + "    float body = coverage * mix(0.84, 0.97, fresnel);\n"
            + "    float halo = (1.0 - coverage) * exp(-max(d, 0.0) / HALO) * 0.22;\n"
            + "    float alpha = body + halo * (1.0 - body);\n"
            + "    vec3 rgb = (min(color, vec3(1.0)) * body + accent * halo * (1.0 - body)) / max(alpha, 0.0001);\n"
            + "    return vec4(rgb, alpha * presence * ACCENT.a);\n"
            + "}\n";

    /** Written out rather than imported: the pipeline compiles this source as it is, without the shader manager. */
    private static final String CORE_UNIFORMS = ""
            + "layout(std140) uniform DynamicTransforms {\n"
            + "    mat4 ModelViewMat;\n"
            + "    vec4 ColorModulator;\n"
            + "    vec3 ModelOffset;\n"
            + "    mat4 TextureMat;\n"
            + "};\n";

    /**
     * 1.21.11's vertex stage. Position.z carries the clock in seconds; UV1 the droplet's center in quarter texels;
     * UV2.x the droplet's strength in 32767ths, UV2.y the nearness in its low byte and the focus in 127ths above.
     */
    public static final String CORE_VERTEX = "#version 330\n"
            + CORE_UNIFORMS
            + "layout(std140) uniform Projection {\n"
            + "    mat4 ProjMat;\n"
            + "};\n"
            + "in vec3 Position;\n"
            + "in vec2 UV0;\n"
            + "in vec4 Color;\n"
            + "in ivec2 UV1;\n"
            + "in ivec2 UV2;\n"
            + "out vec2 texel;\n"
            + "out vec4 vertexColor;\n"
            + "flat out vec2 dropCenter;\n"
            + "flat out vec3 amounts;\n"
            + "flat out float clock;\n"
            + "void main() {\n"
            + "    gl_Position = ProjMat * ModelViewMat * vec4(Position.xy, 0.0, 1.0);\n"
            + "    texel = UV0;\n"
            + "    vertexColor = Color;\n"
            + "    dropCenter = vec2(UV1) / 4.0;\n"
            + "    amounts = vec3(float(UV2.y & 255) / 255.0, float(UV2.x) / 32767.0, float(UV2.y >> 8) / 127.0);\n"
            + "    clock = Position.z;\n"
            + "}\n";

    public static final String CORE_FRAGMENT = "#version 330\n"
            + CORE_UNIFORMS
            + "uniform sampler2D Sampler0;\n"
            + "in vec2 texel;\n"
            + "in vec4 vertexColor;\n"
            + "flat in vec2 dropCenter;\n"
            + "flat in vec3 amounts;\n"
            + "flat in float clock;\n"
            + "out vec4 fragColor;\n"
            + "#define FIELD_SIZE vec2(textureSize(Sampler0, 0))\n"
            + "#define SAMPLE(uv) texture(Sampler0, uv)\n"
            + "#define DROP dropCenter\n"
            + "#define AMOUNTS amounts\n"
            + "#define CLOCK clock\n"
            + "#define ACCENT vertexColor\n"
            + BODY
            + "void main() {\n"
            + "    vec4 shaded = shade(texel) * ColorModulator;\n"
            + "    if (shaded.a <= 0.002) {\n"
            + "        discard;\n"
            + "    }\n"
            + "    fragColor = shaded;\n"
            + "}\n";

    /** GLSL 1.20 for 1.8.9 and 1.12.2: the quad's corners in GUI pixels, field texels as texture coordinates. */
    public static final String LEGACY_VERTEX = "#version 120\n"
            + "varying vec2 texel;\n"
            + "void main() {\n"
            + "    gl_Position = gl_ModelViewProjectionMatrix * gl_Vertex;\n"
            + "    texel = gl_MultiTexCoord0.xy;\n"
            + "}\n";

    /** Uniforms: Amounts holds the nearness, the droplet's strength and the focus, each 0 to 1. */
    public static final String LEGACY_FRAGMENT = "#version 120\n"
            + "uniform sampler2D Field;\n"
            + "uniform vec2 FieldSize;\n"
            + "uniform vec2 Drop;\n"
            + "uniform vec3 Amounts;\n"
            + "uniform float Clock;\n"
            + "uniform vec4 Accent;\n"
            + "varying vec2 texel;\n"
            + "#define FIELD_SIZE FieldSize\n"
            + "#define SAMPLE(uv) texture2D(Field, uv)\n"
            + "#define DROP Drop\n"
            + "#define AMOUNTS Amounts\n"
            + "#define CLOCK Clock\n"
            + "#define ACCENT Accent\n"
            + BODY
            + "void main() {\n"
            + "    vec4 shaded = shade(texel);\n"
            + "    if (shaded.a <= 0.002) {\n"
            + "        discard;\n"
            + "    }\n"
            + "    gl_FragColor = shaded;\n"
            + "}\n";

    private GooShaders() {
    }
}
