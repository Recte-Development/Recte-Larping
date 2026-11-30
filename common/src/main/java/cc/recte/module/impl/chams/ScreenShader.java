package cc.recte.module.impl.chams;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * The full-screen fragment shaders under {@code assets/recte/chams/shaders/}. Each file is written once for both
 * dialects: it samples with {@code texture()}, reads {@code texCoord} and writes {@code fragColor}, and its vec4
 * parameters are declared here, as a std140 block in the core dialect (1.21.11, after vanilla's
 * {@code core/screenquad} vertex shader) or as plain uniforms in legacy GLSL 120 (after
 * {@code FullscreenQuad.LEGACY_VERTEX}). Legacy versions bind the samplers to texture units in the listed order.
 */
public enum ScreenShader {
    HAND_MASK("hand_mask", null, "Before", "After", "HandDepth"),
    EDGE("edge", Parameters.CHAMS, "Source"),
    BLUR("blur", Parameters.CHAMS, "Source"),
    COMPOSITE("composite", Parameters.CHAMS, "Source", "Glow"),
    ECHO("echo", Parameters.ECHO, "Hand", "Scene", "History", "HandDepth"),
    ECHO_FLAME("echo_flame", Parameters.ECHO, "Hand", "Scene", "History", "HandDepth"),
    SELF_HALO("selfvisuals_halo", Parameters.SELF_HALO, "Source", "Mask"),
    BLOOM_BLUR("bloom_blur", Parameters.BLOOM_BLUR, "Source"),
    SELF_REFRACTION("selfvisuals_refraction", Parameters.SELF_REFRACTION, "Source", "Mask", "SceneDepth",
            "GlassDepth"),
    BLOOM("bloom", Parameters.BLOOM, "Source");

    private final String file;
    private final Parameters parameters;
    private final List<String> samplers;
    private String body;

    ScreenShader(String file, Parameters parameters, String... samplers) {
        this.file = file;
        this.parameters = parameters;
        this.samplers = Collections.unmodifiableList(Arrays.asList(samplers));
    }

    /** The parameter block, or null for a shader without parameters. */
    public Parameters parameters() {
        return parameters;
    }

    public List<String> samplers() {
        return samplers;
    }

    /** Full fragment shader source in the core (GLSL 330) or legacy (GLSL 120) dialect. */
    public synchronized String source(boolean core) {
        if (body == null) {
            body = read("/assets/recte/chams/shaders/" + file + ".fsh");
        }
        StringBuilder source = new StringBuilder();
        if (core) {
            source.append("#version 330\nin vec2 texCoord;\nout vec4 fragColor;\n");
            if (parameters != null) {
                source.append("layout(std140) uniform ").append(parameters.blockName).append(" {\n");
                for (String field : parameters.fields) {
                    source.append("    vec4 ").append(field).append(";\n");
                }
                source.append("};\n");
            }
        } else {
            source.append("#version 120\n#define texture texture2D\n#define fragColor gl_FragColor\n")
                    .append("varying vec2 texCoord;\n");
            if (parameters != null) {
                for (String field : parameters.fields) {
                    source.append("uniform vec4 ").append(field).append(";\n");
                }
            }
        }
        return source.append(body).toString();
    }

    /** Writes an ARGB color as red, green, blue and alpha in 0..1, the order of a vec4 parameter. */
    public static void putColor(float[] out, int offset, int argb) {
        out[offset] = (argb >> 16 & 0xFF) / 255f;
        out[offset + 1] = (argb >> 8 & 0xFF) / 255f;
        out[offset + 2] = (argb & 0xFF) / 255f;
        out[offset + 3] = (argb >>> 24) / 255f;
    }

    /** Fills {@code BloomBlurParameters} for one axis of a blur into a target of the given size. */
    public static float[] blurStep(float[] out, boolean horizontal, int width, int height) {
        out[0] = horizontal ? 1f / width : 0;
        out[1] = horizontal ? 0 : 1f / height;
        out[2] = 0;
        out[3] = 0;
        return out;
    }

    /** Fills {@code BloomParameters}: the glow is added at 55 %. */
    public static float[] bloomStrength(float[] out) {
        out[0] = 0.55f;
        out[1] = 0;
        out[2] = 0;
        out[3] = 0;
        return out;
    }

    static String read(String path) {
        try (InputStream in = ScreenShader.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("Missing shader " + path);
            }
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] chunk = new byte[4096];
            for (int read; (read = in.read(chunk)) != -1; ) {
                bytes.write(chunk, 0, read);
            }
            return new String(bytes.toByteArray(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Could not read shader " + path, e);
        }
    }

    /** A shader's vec4 parameters, in block order; the modules fill them as consecutive groups of four floats. */
    public enum Parameters {
        CHAMS("ChamsParameters", "Shape", "Motion", "Color1", "Color2", "Direction", "Pixel"),
        ECHO("EchoParameters", "ResolutionStrengthRadius", "TrailLagCompositeTime", "CameraShiftOuter",
                "MaterialColor", "FlameMotion", "FlameShape"),
        SELF_HALO("SelfHaloParameters", "HaloColor", "HaloShape"),
        BLOOM_BLUR("BloomBlurParameters", "BlurStep"),
        SELF_REFRACTION("SelfRefractionParameters", "Displacement"),
        BLOOM("BloomParameters", "BloomStrength");

        public final String blockName;
        public final List<String> fields;

        Parameters(String blockName, String... fields) {
            this.blockName = blockName;
            this.fields = Collections.unmodifiableList(Arrays.asList(fields));
        }

        public int floatCount() {
            return fields.size() * 4;
        }
    }
}
