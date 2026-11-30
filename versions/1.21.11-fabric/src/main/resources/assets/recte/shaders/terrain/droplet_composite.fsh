#version 330
#moj_import <recte:terrain/material.glsl>

uniform sampler2D SceneColor;
uniform sampler2D SceneDepth;
uniform sampler2D DropletMask;
uniform sampler2D DropletDepth;

#moj_import <recte:terrain/droplet_composite.glsl>

in vec2 texCoord;
out vec4 fragColor;

void main() {
    fragColor = dropletComposite(texCoord, 1.0 / vec2(textureSize(DropletDepth, 0)));
}
