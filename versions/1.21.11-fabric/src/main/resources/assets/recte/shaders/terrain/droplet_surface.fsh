#version 330
#moj_import <recte:terrain/material.glsl>

layout(std140) uniform DropletBatch {
    vec4 Drops[512];
    vec4 CameraRight;
    vec4 CameraUp;
    vec4 SurfaceSize;
};

#moj_import <recte:terrain/droplets.glsl>

flat in vec4 droplet;
out vec4 fragColor;

void main() {
    float depth;
    vec4 normal = dropletSurface(droplet, gl_FragCoord.xy / SurfaceSize.xy, depth);
    if (normal.a < .5) discard;
    gl_FragDepth = depth;
    fragColor = normal;
}
