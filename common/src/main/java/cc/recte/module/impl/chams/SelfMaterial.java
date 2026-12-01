package cc.recte.module.impl.chams;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * The SelfVisuals material shaders under {@code assets/recte/chams/shaders/}: {@code selfvisuals.vsh} and
 * {@code selfvisuals.fsh}, built once per material with its defines and a header for the dialect. The core dialect
 * (1.21.11) reads vanilla's {@code DynamicTransforms} and {@code Projection} blocks and takes the material values
 * packed into each vertex's color, UV1 and UV2. The legacy dialect (GLSL 120) reads the fixed-function matrices and
 * the {@code SelfParameters} uniforms; it works out each vertex's height from the view position turned back into
 * world axes, and the face coordinate of Liquid Glass from the bounds of the box being drawn ({@code SelfBox}).
 */
public enum SelfMaterial {
    /** The skin lit by fixed world lights and tinted toward a color; no style uses it on its own. */
    TINT(true),
    RAINBOW(false, "RAINBOW"),
    HOLOGRAM(true, "HOLOGRAM"),
    /** Flat white coverage for the outline mask, a hair nearer the camera than the body it covers. */
    SILHOUETTE(false, "SILHOUETTE", "DEPTH_BIAS"),
    LIQUID_GLASS(false, "LIQUID_GLASS"),
    /** The glass surface's screen-space normal and strength, for the refraction pass. */
    GLASS_MASK(false, "LIQUID_GLASS", "GLASS_MASK"),
    /** Only the glass highlights, for Model Bloom. */
    GLASS_GLOW(false, "LIQUID_GLASS", "GLASS_GLOW"),
    SOLID(false, "CHAMS_STYLE", "STYLE_SOLID"),
    GLOW(false, "CHAMS_STYLE", "STYLE_GLOW"),
    METALLIC(false, "CHAMS_STYLE", "STYLE_METALLIC"),
    CAMO(false, "CHAMS_STYLE", "STYLE_CAMO"),
    MARBLE(false, "CHAMS_STYLE", "STYLE_MARBLE"),
    GLITTER(false, "CHAMS_STYLE", "STYLE_GLITTER"),
    GHOST(false, "CHAMS_STYLE", "STYLE_GHOST");

    /** One vec4 each, in this order; the material's floats fill them as consecutive groups of four. */
    public static final List<String> PARAMETERS = Collections.unmodifiableList(Arrays.asList("SelfColor",
            "SelfSecondary", "SelfMotion", "SelfEnvironment"));
    /** Legacy uniforms the version sets per draw, besides {@link #PARAMETERS}. */
    public static final List<String> LEGACY_UNIFORMS = Collections.unmodifiableList(Arrays.asList("SelfOrigin",
            "SelfRight", "SelfUp", "SelfBack", "SelfBoxMin", "SelfBoxMax", "SelfTexture"));

    private static String vertexBody;
    private static String fragmentBody;

    private final boolean tintsVertexColor;
    private final List<String> defines;

    SelfMaterial(boolean tintsVertexColor, String... defines) {
        this.tintsVertexColor = tintsVertexColor;
        this.defines = Collections.unmodifiableList(Arrays.asList(defines));
    }

    /** Whether the vertex color is moved toward {@code SelfColor} rather than replaced by it. */
    public boolean tintsVertexColor() {
        return tintsVertexColor;
    }

    public boolean isGlass() {
        return this == LIQUID_GLASS || this == GLASS_MASK || this == GLASS_GLOW;
    }

    public boolean isChams() {
        return defines.contains("CHAMS_STYLE");
    }

    public synchronized String vertex(boolean core) {
        if (vertexBody == null) {
            vertexBody = ScreenShader.read("/assets/recte/chams/shaders/selfvisuals.vsh");
        }
        StringBuilder source = new StringBuilder();
        if (core) {
            source.append("#version 330\n")
                    .append("layout(std140) uniform DynamicTransforms { mat4 ModelViewMat; vec4 ColorModulator; ")
                    .append("vec3 ModelOffset; mat4 TextureMat; };\n")
                    .append("layout(std140) uniform Projection { mat4 ProjMat; };\n")
                    .append("in vec3 Position;\nin vec4 Color;\nin vec2 UV0;\nin ivec2 UV1;\nin ivec2 UV2;\n")
                    .append("in vec3 Normal;\n")
                    .append("#define VARYING out\n#define MODEL_VIEW ModelViewMat\n#define POSITION Position\n")
                    // Vanilla's order, so a copy drawn over a vanilla model lands on exactly its depth.
                    .append("#define CLIP_POSITION (ProjMat * ModelViewMat * vec4(Position, 1.0))\n")
                    .append("#define TEXCOORD UV0\n")
                    // Entity vertices are already in world axes around the camera.
                    .append("#define VIEW_NORMAL (mat3(ModelViewMat) * Normal)\n#define WORLD_NORMAL Normal\n")
                    .append("#define MATERIAL_COLOR Color\n#define MATERIAL_HUE (float(UV2.x) / 4096.0)\n")
                    .append("#define MATERIAL_SECONDARY (vec3(float((UV1.x >> 8) & 255), float(UV1.x & 255), ")
                    .append("float(UV1.y & 255)) / 255.0)\n")
                    .append("#define MATERIAL_SHADING (float((UV1.y >> 8) & 255) / 255.0)\n")
                    .append("#define MATERIAL_PATTERN_SCALE max(float(UV2.y & 65535) / 256.0, 0.05)\n")
                    .append("#define MATERIAL_ENVIRONMENT MATERIAL_SECONDARY\n")
                    .append("#define MATERIAL_FACE vec2(float(UV2.y & 1), float((UV2.y >> 1) & 1))\n");
        } else {
            source.append(legacyUniforms())
                    .append("#define VARYING varying\n#define MODEL_VIEW gl_ModelViewMatrix\n")
                    // Invariant with fixed function, so a copy drawn over a vanilla model lands on exactly its depth.
                    .append("#define CLIP_POSITION ftransform()\n#define POSITION gl_Vertex.xyz\n")
                    .append("#define TEXCOORD gl_MultiTexCoord0.xy\n#define VIEW_NORMAL (gl_NormalMatrix * gl_Normal)\n")
                    .append("#define WORLD_NORMAL toWorld(viewNormal)\n")
                    .append(tintsVertexColor
                            ? "#define MATERIAL_COLOR vec4(mix(gl_Color.rgb, SelfColor.rgb, 0.85), "
                            + "mix(gl_Color.a, 1.0, 0.85) * SelfColor.a)\n"
                            : "#define MATERIAL_COLOR SelfColor\n")
                    .append("#define MATERIAL_HUE (SelfMotion.x + SelfMotion.y * height(toWorld(view.xyz)))\n")
                    .append("#define MATERIAL_SECONDARY SelfSecondary.rgb\n#define MATERIAL_SHADING SelfSecondary.a\n")
                    .append("#define MATERIAL_PATTERN_SCALE max(SelfMotion.w, 0.05)\n")
                    .append("#define MATERIAL_ENVIRONMENT SelfEnvironment.rgb\n")
                    .append("#define MATERIAL_FACE face(gl_Vertex.xyz, gl_Normal)\n")
                    // The view position turned back into world axes, still around the camera.
                    .append("vec3 toWorld(vec3 view) {\n")
                    .append("    return SelfRight.xyz * view.x + SelfUp.xyz * view.y + SelfBack.xyz * view.z;\n}\n")
                    // Height above the feet, or for Horizontal the distance along world X.
                    .append("float height(vec3 world) {\n")
                    .append("    return SelfMotion.z > 0.5 ? world.x - SelfOrigin.x : world.y - SelfOrigin.y;\n}\n")
                    // Where on its face of the box a vertex sits, 0 to 1 along the face's two axes.
                    .append("vec2 face(vec3 position, vec3 normal) {\n")
                    .append("    vec3 f = clamp((position - SelfBoxMin.xyz) / max(SelfBoxMax.xyz - SelfBoxMin.xyz, ")
                    .append("vec3(0.0001)), 0.0, 1.0);\n")
                    .append("    vec3 axis = abs(normal);\n")
                    .append("    return axis.x > axis.y && axis.x > axis.z ? f.yz : axis.y > axis.z ? f.xz : f.xy;\n}\n");
        }
        return appendDefines(source).append(vertexBody).toString();
    }

    public synchronized String fragment(boolean core) {
        if (fragmentBody == null) {
            fragmentBody = ScreenShader.read("/assets/recte/chams/shaders/selfvisuals.fsh");
        }
        StringBuilder source = new StringBuilder();
        if (core) {
            source.append("#version 330\n#define VARYING in\nout vec4 fragColor;\n")
                    .append("#define TEXTURE_SIZE vec2(textureSize(Sampler0, 0))\n");
        } else {
            source.append("#version 120\nuniform vec4 SelfTexture;\n#define VARYING varying\n")
                    .append("#define texture texture2D\n#define fragColor gl_FragColor\n")
                    .append("#define TEXTURE_SIZE SelfTexture.xy\n");
        }
        return appendDefines(source).append(fragmentBody).toString();
    }

    private StringBuilder appendDefines(StringBuilder source) {
        for (String define : defines) {
            source.append("#define ").append(define).append('\n');
        }
        return source;
    }

    private static String legacyUniforms() {
        StringBuilder uniforms = new StringBuilder("#version 120\n");
        for (String name : PARAMETERS) {
            uniforms.append("uniform vec4 ").append(name).append(";\n");
        }
        for (String name : LEGACY_UNIFORMS) {
            uniforms.append("uniform vec4 ").append(name).append(";\n");
        }
        return uniforms.toString();
    }
}
