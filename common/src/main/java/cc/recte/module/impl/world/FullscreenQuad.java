package cc.recte.module.impl.world;

/** The vertex shader of every legacy full-screen pass: a quad drawn with corners at (-1, -1) and (1, 1). */
public final class FullscreenQuad {
    public static final String LEGACY_VERTEX = String.join("\n",
            "#version 120",
            "varying vec2 texCoord;",
            "void main() {",
            "    gl_Position = vec4(gl_Vertex.xy, 0.0, 1.0);",
            "    texCoord = gl_Vertex.xy * 0.5 + 0.5;",
            "}",
            "");

    private FullscreenQuad() {
    }
}
