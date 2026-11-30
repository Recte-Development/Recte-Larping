#version 120
#define texture texture2D
#moj_import "material.glsl"

uniform sampler2D SceneColor;
uniform sampler2D SceneDepth;

#moj_import <recte:terrain/passes.glsl>

varying vec2 texCoord;

void main() {
    gl_FragColor = underwaterGrade(texCoord);
}
