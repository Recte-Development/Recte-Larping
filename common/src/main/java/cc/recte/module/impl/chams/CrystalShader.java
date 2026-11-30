package cc.recte.module.impl.chams;

/**
 * The Crystal View shaders under {@code assets/recte/chams/shaders/}: one vertex shader and a fragment shader per
 * kind, each written once and given a header for its dialect. The core dialect (1.21.11) reads vanilla's
 * {@code DynamicTransforms} and {@code Projection} blocks and the {@code CrystalParameters} block, and its vertices
 * carry the extra floats as the bits of UV1 and UV2. The legacy dialect (GLSL 120) reads the fixed-function matrices,
 * the extra floats from texture unit 1, and for skins the per-draw {@code SkinParameters}: strength, seed, layer and
 * the eye's world height.
 */
public enum CrystalShader {
    SHAPE("crystal_shape"),
    SKIN("crystal_skin"),
    POP("crystal_pop");

    private static final String PARAMETERS = "vec4 CrystalA; vec4 CrystalB; vec4 CrystalRight; vec4 CrystalUp; "
            + "vec4 CrystalBack;";
    private static String vertexBody;

    private final String file;
    private String fragmentBody;

    CrystalShader(String file) {
        this.file = file;
    }

    public synchronized String vertex(boolean core) {
        if (vertexBody == null) {
            vertexBody = ScreenShader.read("/assets/recte/chams/shaders/crystal.vsh");
        }
        StringBuilder source = new StringBuilder();
        if (core) {
            source.append("#version 330\n")
                    .append("layout(std140) uniform DynamicTransforms { mat4 ModelViewMat; vec4 ColorModulator; ")
                    .append("vec3 ModelOffset; mat4 TextureMat; };\n")
                    .append("layout(std140) uniform Projection { mat4 ProjMat; };\n")
                    .append("layout(std140) uniform CrystalParameters { ").append(PARAMETERS).append(" };\n")
                    .append("in vec3 Position;\nin vec4 Color;\nin vec2 UV0;\nin ivec2 UV1;\nin ivec2 UV2;\n")
                    .append("in vec3 Normal;\n")
                    .append("#define VARYING out\n#define MODEL_VIEW ModelViewMat\n#define POSITION Position\n")
                    .append("#define TEXCOORD UV0\n#define COLOR Color\n")
                    .append("#define AUX vec2(uintBitsToFloat((uint(UV1.x) & 65535u) | ((uint(UV1.y) & 65535u) << 16)), ")
                    .append("uintBitsToFloat((uint(UV2.x) & 65535u) | ((uint(UV2.y) & 65535u) << 16)))\n");
        } else {
            source.append(legacyUniforms())
                    .append("#define VARYING varying\n#define MODEL_VIEW gl_ModelViewMatrix\n")
                    .append("#define ProjMat gl_ProjectionMatrix\n#define POSITION gl_Vertex.xyz\n")
                    .append("#define TEXCOORD gl_MultiTexCoord0.xy\n#define COLOR gl_Color\n");
            if (this == SKIN) {
                // World height from the view position turned back into world axes, plus the eye's height.
                source.append("#define AUX vec2(dot(view.xyz, vec3(CrystalRight.y, CrystalUp.y, CrystalBack.y)) ")
                        .append("+ SkinParameters.w, SkinParameters.y)\n");
            } else {
                source.append("#define AUX gl_MultiTexCoord1.xy\n");
            }
        }
        return source.append(vertexBody).toString();
    }

    /** The fragment shader of a style variant, 0 to 3 for shapes and 0 to 2 for skins. */
    public synchronized String fragment(boolean core, int variant) {
        if (fragmentBody == null) {
            fragmentBody = ScreenShader.read("/assets/recte/chams/shaders/" + file + ".fsh");
        }
        StringBuilder source = new StringBuilder();
        if (core) {
            source.append("#version 330\n")
                    .append("layout(std140) uniform Projection { mat4 ProjMat; };\n")
                    .append("layout(std140) uniform CrystalParameters { ").append(PARAMETERS).append(" };\n")
                    .append("#define VARYING in\nout vec4 fragColor;\n")
                    .append("#define SKIN_UV vColor.rg\n#define SKIN_LAYER floor(vColor.b * 2.0 + 0.5)\n")
                    .append("#define SKIN_K (vColor.a * 2.0)\n#define SKIN_SEED vAux.y\n#define SKIN_WORLD_Y vAux.x\n");
        } else {
            source.append(legacyUniforms())
                    .append("#define VARYING varying\n#define texture texture2D\n#define fragColor gl_FragColor\n")
                    .append("#define ProjMat gl_ProjectionMatrix\n")
                    // The vanilla crystal's faces are 8 texel squares of its 64 by 32 texture.
                    .append("#define SKIN_UV fract(vUV * vec2(8.0, 4.0))\n#define SKIN_LAYER SkinParameters.z\n")
                    .append("#define SKIN_K SkinParameters.x\n#define SKIN_SEED vAux.y\n#define SKIN_WORLD_Y vAux.x\n");
        }
        return source.append("#define CRYSTAL_VARIANT ").append(variant).append('\n').append(fragmentBody).toString();
    }

    private static String legacyUniforms() {
        return "#version 120\nuniform vec4 CrystalA;\nuniform vec4 CrystalB;\nuniform vec4 CrystalRight;\n"
                + "uniform vec4 CrystalUp;\nuniform vec4 CrystalBack;\nuniform vec4 SkinParameters;\n";
    }
}
