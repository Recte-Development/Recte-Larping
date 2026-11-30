#version 330

layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};

// GUI pixels from the shape's center, before the pose.
in vec2 local;
flat in vec2 halfSize;
flat in float radius;
// Zero fills the shape.
flat in float thickness;
in vec4 vertexColor;

#ifdef BLURRED
// The blurred copy of the framebuffer, the same size.
uniform sampler2D Sampler0;
#endif

out vec4 fragColor;

// Signed distance to the outline of the rounded box, negative inside.
float roundedBox(vec2 p) {
    vec2 q = abs(p) - halfSize + radius;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - radius;
}

void main() {
    float dist = roundedBox(local);
    // GUI pixels per screen pixel, so edges fade over one screen pixel at any GUI scale or pose.
    float pixel = max(0.5 * (fwidth(local.x) + fwidth(local.y)), 0.0001);
    float coverage = clamp(0.5 - dist / pixel, 0.0, 1.0);
    if (thickness > 0.0) {
        coverage -= clamp(0.5 - (dist + thickness) / pixel, 0.0, 1.0);
    }
#ifdef BLURRED
    vec4 color = vec4(texelFetch(Sampler0, ivec2(gl_FragCoord.xy), 0).rgb, 1.0) * vertexColor * ColorModulator;
#else
    vec4 color = vertexColor * ColorModulator;
#endif
    color.a *= coverage;
    if (color.a == 0.0) {
        discard;
    }
    fragColor = color;
}
