#version 120
// One camera-facing square per droplet, a little larger than the sphere: the droplet's camera-relative center
// and radius arrive on texture unit 1, the square's corner on unit 0.
#moj_import "material.glsl"

uniform vec3 CameraRight;
uniform vec3 CameraUp;

varying vec4 droplet;

void main() {
    droplet = gl_MultiTexCoord1;
    vec2 corner = gl_MultiTexCoord0.xy;
    vec3 p = droplet.xyz + (CameraRight * corner.x + CameraUp * corner.y) * droplet.w * 1.6;
    gl_Position = ViewProjection * vec4(p, 1.0);
}
