#version 120
#moj_import <recte:terrain/snowflake.glsl>

varying vec2 texCoord0;
varying vec4 vertexColor;

void main() {
    gl_FragColor = snowflake(texCoord0, vertexColor);
    if (gl_FragColor.a < .002) discard;
}
