package cc.recte.module.impl.sky;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;

/**
 * GLSL for the sky programs and the geometry they draw. Each program body under {@code assets/recte/sky/} serves
 * both dialects: the preamble added here declares its inputs, output and {@code SkyPalette} uniforms in the
 * dialect's terms. GLSL 1.20 gets {@code RECTE_LEGACY} defined, which the bodies test where GLSL 3.30's unsigned
 * integer hashes need float stand-ins.
 */
public final class SkyShaders {
    public enum Dialect {
        /** GLSL 3.30 core, for 1.21.11's render pipelines: uniform blocks and in/out variables. */
        CORE,
        /** GLSL 1.20, for the LWJGL 2 contexts of 1.8.9 and 1.12.2: plain uniforms and fixed-function matrices. */
        LEGACY
    }

    /** The world programs' sky cube: 36 vertices, two triangles per face, corners at plus or minus one. */
    public static final float[] CUBE = cube();
    /** One triangle covering the whole screen, for the shader programs. */
    public static final float[] SCREEN_TRIANGLE = {-1, -1, 0, 3, -1, 0, -1, 3, 0};

    private static final String TRANSFORMS = String.join("\n",
            "layout(std140) uniform DynamicTransforms {",
            "    mat4 ModelViewMat;",
            "    vec4 ColorModulator;",
            "    vec3 ModelOffset;",
            "    mat4 TextureMat;",
            "};",
            "layout(std140) uniform Projection {",
            "    mat4 ProjMat;",
            "};",
            "");

    /** What the fragment bodies use from GLSL 3.30, in GLSL 1.20 terms. */
    private static final String LEGACY_FRAGMENT = String.join("\n",
            "#define fragColor gl_FragColor",
            "#define texture texture2D",
            "#define textureLod(s, uv, lod) texture2D(s, uv)",
            "#define tanh skyTanh",
            "vec3 skyTanh(vec3 x) {",
            "    return 1.0 - 2.0 / (exp(2.0 * x) + 1.0);",
            "}",
            "");

    private SkyShaders() {
    }

    public static String vertex(SkyStyle style, Dialect dialect) throws IOException {
        StringBuilder source = new StringBuilder(header(dialect));
        if (dialect == Dialect.CORE) {
            source.append("in vec3 Position;\nout vec3 skyDirection;\n");
        } else {
            source.append("#define Position gl_Vertex.xyz\nvarying vec3 skyDirection;\n");
        }
        if (style.isWorld()) {
            source.append(dialect == Dialect.CORE ? TRANSFORMS
                    : "#define ModelViewMat gl_ModelViewMatrix\n#define ProjMat gl_ProjectionMatrix\n");
            return withBody(source, dialect, "world/dome.vsh");
        }
        source.append(palette(SkyLayout.SHADER, dialect));
        return withBody(source, dialect, "shader/fullscreen.vsh");
    }

    public static String fragment(SkyStyle style, Dialect dialect) throws IOException {
        StringBuilder source = new StringBuilder(header(dialect));
        if (dialect == Dialect.CORE) {
            source.append("in vec3 skyDirection;\nout vec4 fragColor;\n");
        } else {
            source.append("varying vec3 skyDirection;\n").append(LEGACY_FRAGMENT);
        }
        source.append(palette(style.layout(), dialect));
        return withBody(source, dialect, style.program() + ".fsh");
    }

    private static String header(Dialect dialect) {
        return dialect == Dialect.CORE ? "#version 330\n" : "#version 120\n#define RECTE_LEGACY\n";
    }

    private static String palette(SkyLayout layout, Dialect dialect) {
        StringBuilder declarations = new StringBuilder();
        if (dialect == Dialect.CORE) {
            declarations.append("layout(std140) uniform SkyPalette {\n");
            for (String field : layout.fields()) {
                declarations.append("    vec4 ").append(field).append(";\n");
            }
            return declarations.append("};\n").toString();
        }
        for (String field : layout.fields()) {
            declarations.append("uniform vec4 ").append(field).append(";\n");
        }
        return declarations.toString();
    }

    private static String withBody(StringBuilder source, Dialect dialect, String file) throws IOException {
        // Compile errors then point at the body's own lines. GLSL 1.20 numbers the next line #line + 1.
        source.append(dialect == Dialect.CORE ? "#line 1\n" : "#line 0\n");
        String resource = "/assets/recte/sky/" + file;
        try (InputStream in = SkyShaders.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IOException("Missing sky shader " + resource);
            }
            Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8);
            char[] chunk = new char[8192];
            for (int read; (read = reader.read(chunk)) != -1; ) {
                source.append(chunk, 0, read);
            }
        }
        return source.toString();
    }

    private static float[] cube() {
        float[][] corners = {
                {-1, -1, -1}, {1, -1, -1}, {1, 1, -1}, {-1, 1, -1},
                {-1, -1, 1}, {1, -1, 1}, {1, 1, 1}, {-1, 1, 1}};
        int[][] faces = {{0, 1, 2, 3}, {5, 4, 7, 6}, {4, 0, 3, 7}, {1, 5, 6, 2}, {3, 2, 6, 7}, {4, 5, 1, 0}};
        int[] triangles = {0, 1, 2, 0, 2, 3};
        float[] vertices = new float[faces.length * triangles.length * 3];
        int i = 0;
        for (int[] face : faces) {
            for (int corner : triangles) {
                for (float coordinate : corners[face[corner]]) {
                    vertices[i++] = coordinate;
                }
            }
        }
        return vertices;
    }
}
