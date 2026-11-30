#version 120
// Flakes come as quads in camera-relative world positions.
#moj_import "material.glsl"

varying vec2 texCoord0;
varying vec4 vertexColor;

void main() {
    gl_Position = ViewProjection * vec4(gl_Vertex.xyz, 1.0);
    texCoord0 = gl_MultiTexCoord0.xy;
    vertexColor = gl_Color;
}
