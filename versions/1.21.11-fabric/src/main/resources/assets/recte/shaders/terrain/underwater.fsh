#version 330
#moj_import <recte:terrain/material.glsl>

uniform sampler2D SceneColor;
uniform sampler2D SceneDepth;

#moj_import <recte:terrain/passes.glsl>

in vec2 texCoord;
out vec4 fragColor;

void main() {
    fragColor = underwaterGrade(texCoord);
}
