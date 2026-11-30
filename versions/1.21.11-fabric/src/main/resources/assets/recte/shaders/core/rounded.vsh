#version 330

// Written out instead of #moj_import-ed: Recte compiles this file as it is, so that it works on the loading
// screen before the shader manager has loaded anything, and only the shader manager resolves imports.
layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};
layout(std140) uniform Projection {
    mat4 ProjMat;
};

in vec3 Position;
in vec2 UV0;
in vec4 Color;
in ivec2 UV1;

out vec2 local;
flat out vec2 halfSize;
flat out float radius;
flat out float thickness;
out vec4 vertexColor;

void main() {
    // Position.z is not depth but the margin the quad leaves around the shape for its anti-aliased edge.
    gl_Position = ProjMat * ModelViewMat * vec4(Position.xy, 0.0, 1.0);
    local = UV0;
    halfSize = abs(UV0) - Position.z;
    // Sixteenths of a GUI pixel.
    radius = float(UV1.x) / 16.0;
    thickness = float(UV1.y) / 16.0;
    vertexColor = Color;
}
