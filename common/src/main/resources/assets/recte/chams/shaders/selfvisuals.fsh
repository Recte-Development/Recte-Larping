// SelfVisuals material, one style per build: SelfMaterial adds the style's defines after the dialect header.
// vertexColor carries the material color and the pass alpha; hue carries the rainbow position, the pattern phase
// or the glass flow phase. The header defines TEXTURE_SIZE, the size of Sampler0 in texels.
uniform sampler2D Sampler0;

VARYING vec2 texCoord0;
VARYING vec4 vertexColor;
VARYING float hue;
VARYING float surfaceLight;
VARYING vec3 viewPosition;
VARYING vec3 viewNormal;
VARYING vec3 secondaryColor;
VARYING float shading;
VARYING float patternScale;
VARYING vec3 environmentColor;
VARYING vec2 faceCoord;

const float PI = 3.14159265;
const vec3 KEY_LIGHT = vec3(-0.35, 0.8, 0.45);

float luminance(vec3 color) {
    return dot(color, vec3(0.2126, 0.7152, 0.0722));
}

vec3 spectrum(float h) {
    return clamp(abs(fract(h + vec3(0.0, 2.0 / 3.0, 1.0 / 3.0)) * 6.0 - 3.0) - 1.0, 0.0, 1.0);
}

vec3 tangentOf(vec3 n) {
    return normalize(abs(n.y) > 0.9 ? cross(n, vec3(1.0, 0.0, 0.0)) : cross(n, vec3(0.0, 1.0, 0.0)));
}

#ifdef CHAMS_STYLE
float cell(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
}

float valueNoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(cell(i), cell(i + vec2(1.0, 0.0)), f.x), mix(cell(i + vec2(0.0, 1.0)), cell(i + vec2(1.0, 1.0)), f.x),
            f.y);
}

float fbm(vec2 p) {
    float sum = 0.0;
    float amplitude = 0.5;
    for (int octave = 0; octave < 4; octave++) {
        sum += valueNoise(p) * amplitude;
        p = p * 2.03 + vec2(17.1, 9.7);
        amplitude *= 0.5;
    }
    // The four amplitudes add up to 0.9375.
    return sum / 0.9375;
}
#endif

void main() {
#ifdef DEPTH_BIAS
    // A hair nearer the camera, so the silhouette never loses the depth test to the body it covers.
    gl_FragDepth = 1.0 - (1.0 - gl_FragCoord.z) * 1.0003;
#endif
    vec4 skin = texture(Sampler0, texCoord0);
    if (skin.a < 0.1) {
        discard;
    }
#if defined(LIQUID_GLASS)
    vec3 n0 = normalize(viewNormal);
    vec3 v = normalize(-viewPosition);
    float flow = sin(texCoord0.y * 50.0 + hue) * cos(texCoord0.x * 46.0 - 2.0 * hue);
    vec3 t = tangentOf(n0);
    vec3 b = cross(n0, t);
    // Ripples tilt the normal for the reflections without moving the silhouette.
    vec3 n = normalize(n0 + t * flow * 0.065 + b * sin(texCoord0.x * 31.0 + texCoord0.y * 23.0 + 2.0 * hue) * 0.045);
    float fresnel = pow(1.0 - abs(dot(n, v)), 3.5);
    float gloss = vertexColor.r;
    float edge = vertexColor.g;
    float iridescence = vertexColor.b;
    vec3 r = reflect(-v, n);
    vec3 sky = max(environmentColor, vec3(0.16, 0.22, 0.3));
    vec3 environment = mix(vec3(0.025, 0.04, 0.06), sky * 0.8 + vec3(0.12, 0.17, 0.21), smoothstep(-0.6, 0.55, r.y))
            + sky * exp(-50.0 * r.y * r.y) * 0.2;
    float key = pow(max(0.0, dot(r, normalize(KEY_LIGHT))), mix(8.0, 150.0, gloss));
    float strip = pow(max(0.0, 1.0 - abs(r.x * 0.65 + r.y * 0.35 - 0.12) * 2.5), mix(5.0, 35.0, gloss));
    vec3 interference = 0.5 + 0.5 * cos(vec3(0.0, 2.1, 4.2) + fresnel * 9.0 + flow * 0.3);
    // A thin bright line along every edge of every box face.
    float edgeDistance = min(min(faceCoord.x, 1.0 - faceCoord.x), min(faceCoord.y, 1.0 - faceCoord.y));
    float rimWidth = max(fwidth(faceCoord.x), fwidth(faceCoord.y)) * 1.15;
    float rim = 1.0 - smoothstep(0.0, max(0.0001, rimWidth), edgeDistance);
    vec3 highlight = vec3(0.78, 0.9, 1.0) * (fresnel * edge * 1.1 + key * (0.3 + gloss) + strip * (0.16 + 0.38 * gloss))
            + vec3(0.72, 0.86, 1.0) * rim * edge * (0.22 + 0.32 * fresnel);
#if defined(GLASS_MASK)
    fragColor = vec4(clamp(n.xy * 0.35 + 0.5, 0.0, 1.0), 0.0, skin.a * vertexColor.a * (0.35 + 0.65 * fresnel));
#elif defined(GLASS_GLOW)
    fragColor = vec4(highlight + interference * iridescence * fresnel * 0.15,
            skin.a * vertexColor.a * fresnel * edge * 0.45);
#else
    vec3 color = skin.rgb * 0.1 + environment * (0.72 + 0.24 * gloss) + highlight
            + interference * iridescence * (0.04 + 0.13 * fresnel);
    fragColor = vec4(color, skin.a * vertexColor.a * (0.74 + 0.26 * fresnel));
#endif
#elif defined(CHAMS_STYLE)
    vec3 primary = vertexColor.rgb;
    vec3 n = normalize(viewNormal);
    vec3 v = normalize(-viewPosition);
    float facing = max(dot(n, v), 0.0);
    float lit = mix(1.0, clamp((surfaceLight - 0.58) * 1.6 + 0.42, 0.3, 1.12), shading);
    float detail = luminance(skin.rgb);
    // In texels over 8, so a pattern has the same size on skins, armor and items whatever their texture's size.
    vec2 p = texCoord0 * TEXTURE_SIZE * patternScale / 8.0;
    float angle = hue * 2.0 * PI;
    vec2 drift = vec2(cos(angle), sin(angle)) * 0.6;
    float alpha = skin.a * vertexColor.a;
    vec3 color;
#if defined(STYLE_SOLID)
    color = primary * lit;
#elif defined(STYLE_GLOW)
    color = mix(primary, vec3(1.0), 0.12 + 0.3 * pow(1.0 - facing, 2.0)) * 1.08;
#elif defined(STYLE_METALLIC)
    // The skin's detail tilts each texel's normal, like hammered metal, so its features catch the light.
    vec3 t = tangentOf(n);
    n = normalize(n + (t * (detail - 0.5) + cross(n, t) * (fract(detail * 7.0) - 0.5) * 0.5) * 0.35);
    vec3 r = reflect(-v, n);
    vec3 environment = mix(secondaryColor * 0.45 + primary * 0.08, mix(primary, vec3(1.0), 0.25),
            smoothstep(-0.4, 0.65, r.y)) + mix(primary, vec3(1.0), 0.5) * exp(-24.0 * r.y * r.y) * 0.55;
    float fresnel = pow(1.0 - max(dot(n, v), 0.0), 4.0);
    float key = pow(max(dot(r, normalize(KEY_LIGHT)), 0.0), 70.0);
    float fill = pow(max(dot(r, normalize(vec3(0.7, 0.15, -0.6))), 0.0), 12.0);
    color = environment * mix(primary * 1.15, vec3(1.0), fresnel * 0.6)
            + mix(primary, vec3(1.0), 0.6) * (key * 1.6 + fill * 0.35);
    color *= mix(1.0, lit * 1.05, shading * 0.5);
#elif defined(STYLE_CAMO)
    float field = fbm(p * 0.55 + drift);
    float blotch = fbm(p * 0.9 + vec2(13.1, 4.7) - drift * 0.7);
    float aa = fwidth(field) * 1.5 + 0.015;
    color = mix(secondaryColor, primary, smoothstep(0.44 - aa, 0.44 + aa, field));
    color = mix(color, mix(primary, vec3(1.0), 0.45), smoothstep(0.6 - aa, 0.6 + aa, blotch) * 0.85);
    color *= lit * (0.92 + 0.16 * detail);
#elif defined(STYLE_MARBLE)
    float warp = fbm(p * 0.45 + drift);
    float vein = abs(sin((p.x * 0.55 + p.y * 0.35 + warp * 5.5) * PI));
    float thin = abs(sin((p.x * 0.3 - p.y * 0.8 + warp * 9.0 + 1.7) * PI));
    float width = fwidth(vein) + 0.03;
    float lines = (1.0 - smoothstep(0.0, 0.1 + width, vein)) * 0.95 + (1.0 - smoothstep(0.0, 0.04 + width, thin)) * 0.55;
    vec3 stone = mix(primary * 0.82, mix(primary, vec3(1.0), 0.3), fbm(p * 1.3 - drift));
    color = mix(stone, secondaryColor, clamp(lines, 0.0, 1.0));
    color = color * lit + pow(max(dot(reflect(-v, n), normalize(KEY_LIGHT)), 0.0), 40.0) * 0.35;
#elif defined(STYLE_GLITTER)
    vec2 grain = p * 6.0;
    vec2 id = floor(grain);
    // Eight twinkles per phase cycle, a whole number, so the twinkle does not jump when the phase wraps.
    float twinkle = pow(0.5 + 0.5 * sin(angle * 8.0 + cell(id) * 40.0), 8.0);
    float spark = step(0.62, cell(id + 3.7)) * twinkle;
    // Flakes smaller than a pixel would only shimmer, so they fade out.
    float visible = 1.0 - smoothstep(0.3, 0.9, max(length(dFdx(grain)), length(dFdy(grain))));
    color = mix(secondaryColor, primary, 0.35 + 0.65 * cell(id + 9.1)) * lit * (0.85 + 0.3 * detail);
    color += mix(primary, vec3(1.0), 0.65) * spark * visible * (0.6 + 0.9 * pow(1.0 - facing, 1.5) + 0.6 * facing);
#else
    // STYLE_GHOST: a faint core with bright grazing edges, so overlapping parts stay readable.
    float rim = pow(1.0 - facing, 2.2);
    color = mix(primary * 0.55, mix(primary, vec3(1.0), 0.4), rim) * (0.85 + 0.3 * detail);
    alpha *= 0.16 + 0.74 * rim;
#endif
    fragColor = vec4(color, alpha);
#elif defined(RAINBOW)
    vec3 color = mix(vec3(1.0), spectrum(hue), vertexColor.r) * vertexColor.g;
    float light = clamp((surfaceLight - 0.58) * 1.6 + 0.36, 0.34, 1.0);
    fragColor = vec4(color * mix(0.3, 1.0, sqrt(luminance(skin.rgb))) * light, skin.a * vertexColor.a);
#elif defined(SILHOUETTE)
    fragColor = vec4(vertexColor.rgb, skin.a * vertexColor.a);
#elif defined(HOLOGRAM)
    float scanLine = 0.72 + 0.28 * sin(gl_FragCoord.y * 1.6);
    fragColor = vec4(mix(skin.rgb, vec3(1.0), 0.75) * vertexColor.rgb, skin.a * vertexColor.a * scanLine);
#else
    fragColor = vec4(skin.rgb * vertexColor.rgb * surfaceLight, skin.a * vertexColor.a);
#endif
}
