#version 330
#moj_import <recte:terrain/snowflake.glsl>

in vec2 texCoord0;
in vec4 vertexColor;
out vec4 fragColor;

void main() {
    fragColor = snowflake(texCoord0, vertexColor);
    if (fragColor.a < .002) discard;
}
