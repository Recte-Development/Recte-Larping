#version 120
#define texture texture2D
#moj_import "material.glsl"

uniform vec2 ScreenSize;

#moj_import <recte:terrain/droplets.glsl>

varying vec4 droplet;

void main() {
    float depth;
    vec4 normal = dropletSurface(droplet, gl_FragCoord.xy / ScreenSize, depth);
    if (normal.a < .5) discard;
    gl_FragDepth = depth;
    gl_FragColor = normal;
}
