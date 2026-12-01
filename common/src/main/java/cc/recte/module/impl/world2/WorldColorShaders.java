package cc.recte.module.impl.world2;

/**
 * GLSL for WorldColor. The grade runs over the finished world and hand: in the core dialect (1.21.11, a fragment
 * shader for vanilla's {@code core/screenquad}) and the legacy GLSL 120 dialect (with the world package's
 * {@code FullscreenQuad.LEGACY_VERTEX}), reading a copy of the frame as {@code Source}. Its parameters, filled by
 * {@code WorldColor.gradeUniforms}:
 * <ul>
 *     <li>{@code Controls}: saturation, contrast, exposure in stops, gamma</li>
 *     <li>{@code Tint}: overall tint, vignette strength</li>
 *     <li>{@code Shadows}, {@code Highlights}: tints of the dark and bright regions</li>
 * </ul>
 * 1.21.11 builds its lightmap on the GPU, so it also gets {@link #CORE_LIGHTMAP}.
 */
public final class WorldColorShaders {
    private static final String GRADE = String.join("\n",
            "vec4 grade(vec4 source, vec2 uv) {",
            "    vec3 color = source.rgb;",
            "    float luma = dot(color, vec3(0.2126, 0.7152, 0.0722));",
            "    color = mix(vec3(luma), color, Controls.x) * exp2(Controls.z);",
            "    color = (color - 0.5) * Controls.y + 0.5;",
            "    // Shadow and highlight tints split by the luminance the pixel had before grading.",
            "    float bright = smoothstep(0.1, 0.9, luma);",
            "    color = max(color, vec3(0.0)) * Tint.rgb * mix(Shadows.rgb, Highlights.rgb, bright);",
            "    color = pow(color, vec3(1.0 / Controls.w));",
            "    vec2 centered = uv * 2.0 - 1.0;",
            "    color *= 1.0 - smoothstep(0.25, 1.6, dot(centered, centered)) * Tint.a;",
            "    return vec4(clamp(color, 0.0, 1.0), source.a);",
            "}",
            "");

    /** Sampler {@code Source}; uniform block {@code Grade}. */
    public static final String CORE_GRADE = String.join("\n",
            "#version 330",
            "uniform sampler2D Source;",
            "layout(std140) uniform Grade {",
            "    vec4 Controls;",
            "    vec4 Tint;",
            "    vec4 Shadows;",
            "    vec4 Highlights;",
            "};",
            "in vec2 texCoord;",
            "out vec4 fragColor;",
            GRADE,
            "void main() {",
            "    fragColor = grade(texture(Source, texCoord), texCoord);",
            "}",
            "");

    public static final String LEGACY_GRADE = String.join("\n",
            "#version 120",
            "uniform sampler2D Source;",
            "uniform vec4 Controls;",
            "uniform vec4 Tint;",
            "uniform vec4 Shadows;",
            "uniform vec4 Highlights;",
            "varying vec2 texCoord;",
            GRADE,
            "void main() {",
            "    gl_FragColor = grade(texture2D(Source, texCoord), texCoord);",
            "}",
            "");

    /**
     * Vanilla 1.21.11's lightmap with every light contribution multiplied by {@code LightTint.rgb}, from
     * {@code WorldColor.lightTint}, before darkness and the brightness curve: block light, sky light and the ambient
     * light of dimensions like the Nether all take the tint. Uniform blocks {@code LightmapInfo}, filled by vanilla,
     * and {@code RecteLightTint}.
     */
    public static final String CORE_LIGHTMAP = String.join("\n",
            "#version 330",
            "layout(std140) uniform LightmapInfo {",
            "    float AmbientLightFactor;",
            "    float SkyFactor;",
            "    float BlockFactor;",
            "    float NightVisionFactor;",
            "    float DarknessScale;",
            "    float DarkenWorldFactor;",
            "    float BrightnessFactor;",
            "    vec3 SkyLightColor;",
            "    vec3 AmbientColor;",
            "} lightmapInfo;",
            "layout(std140) uniform RecteLightTint {",
            "    vec4 LightTint;",
            "};",
            "in vec2 texCoord;",
            "out vec4 fragColor;",
            "",
            "float brightness(float level) {",
            "    return level / (4.0 - 3.0 * level);",
            "}",
            "",
            "// Vanilla's brightness curve on the largest channel; black stays black, where vanilla would divide by 0.",
            "vec3 brightened(vec3 color) {",
            "    float largest = max(max(color.r, color.g), color.b);",
            "    if (largest <= 0.0) {",
            "        return vec3(0.0);",
            "    }",
            "    float inverted = 1.0 - largest;",
            "    return color * ((1.0 - inverted * inverted * inverted * inverted) / largest);",
            "}",
            "",
            "void main() {",
            "    float block = brightness(floor(texCoord.x * 16.0) / 15.0) * lightmapInfo.BlockFactor;",
            "    float sky = brightness(floor(texCoord.y * 16.0) / 15.0) * lightmapInfo.SkyFactor;",
            "    // Torchlight dips toward yellow in the middle of its range and turns white at full strength.",
            "    vec3 color = vec3(block,",
            "            block * ((block * 0.6 + 0.4) * 0.6 + 0.4),",
            "            block * (block * block * 0.6 + 0.4));",
            "    color = mix(color, lightmapInfo.AmbientColor, lightmapInfo.AmbientLightFactor);",
            "    color += lightmapInfo.SkyLightColor * sky;",
            "    color = mix(color, vec3(0.75), 0.04);",
            "    if (lightmapInfo.AmbientLightFactor == 0.0) {",
            "        color = mix(color, color * vec3(0.7, 0.6, 0.6), lightmapInfo.DarkenWorldFactor);",
            "    }",
            "    if (lightmapInfo.NightVisionFactor > 0.0) {",
            "        float largest = max(color.r, max(color.g, color.b));",
            "        if (largest < 1.0) {",
            "            color = mix(color, color / largest, lightmapInfo.NightVisionFactor);",
            "        }",
            "    }",
            "    color *= LightTint.rgb;",
            "    if (lightmapInfo.AmbientLightFactor == 0.0) {",
            "        color -= vec3(lightmapInfo.DarknessScale);",
            "    }",
            "    color = clamp(color, 0.0, 1.0);",
            "    color = mix(color, brightened(color), lightmapInfo.BrightnessFactor);",
            "    fragColor = vec4(mix(color, vec3(0.75) * LightTint.rgb, 0.04), 1.0);",
            "}",
            "");

    private WorldColorShaders() {
    }
}
