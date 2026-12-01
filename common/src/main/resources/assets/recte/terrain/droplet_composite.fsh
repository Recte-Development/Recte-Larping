#version 120
#define texture texture2D
#moj_import "material.glsl"

uniform sampler2D SceneColor;
uniform sampler2D SceneDepth;
uniform sampler2D DropletMask;
uniform sampler2D DropletDepth;
uniform vec2 ScreenSize;

#moj_import <recte:terrain/droplet_composite.glsl>

varying vec2 texCoord;

void main() {
    gl_FragColor = dropletComposite(texCoord, 1.0 / ScreenSize);
}
