#version 120
// Chunk terrain with the materials, drawn by the fixed-function pipeline's vertex arrays: positions come
// chunk-relative with the chunk's offset in the model-view matrix, the lightmap coordinate on texture unit 1.
#moj_import "material.glsl"
#moj_import <recte:terrain/vertex.glsl>
#moj_import <recte:terrain/snow.glsl>

// The camera's rotation (world-aligned to eye space) and its inverse.
uniform mat3 ViewRotation;
uniform mat3 ViewRotationInverse;

varying vec4 vertexColor;
varying vec2 texCoord0;
varying vec2 lightCoord;
varying vec3 eyePosition;
varying vec3 materialPosition;
varying vec3 materialWorld;
varying vec3 materialBasePosition;
varying float materialSkyLight;
varying float materialSnowCap;
varying float materialSnowEligible;
#ifdef RECTE_WATER
varying float waterCode;
#endif

void main() {
    vec4 eye = gl_ModelViewMatrix * gl_Vertex;
    vec3 p = ViewRotationInverse * eye.xyz;
    materialBasePosition = p;
    vec3 world = p + CameraWorld.xyz;
    vec4 color = gl_Color;
    int code = int(gl_Color.a * 255.0 + 0.5);
    float skyLight = gl_MultiTexCoord1.y / 240.0;
    vec3 offset = vec3(0.0);
#ifdef RECTE_WATER
    int kind = waterKindOf(code);
    waterCode = float(code);
    if (kind != 0) {
        color.a = 1.0;
        offset.y += waterWave(kind, fract(gl_Vertex.y), p.xz);
    }
#else
    if (isTagged(code)) color.a = 1.0;
    offset += foliageOffset(code, world);
    if (code == 252 && Snow.x > 0.0) {
        offset.y += snowDisplacement(world, materialBasePosition, smoothstep(.92, .99, skyLight), true);
    }
#endif
    p += offset;
    eye.xyz += ViewRotation * offset;
    gl_Position = gl_ProjectionMatrix * eye;
    eyePosition = eye.xyz;
    vertexColor = color;
    texCoord0 = gl_MultiTexCoord0.xy;
    lightCoord = (gl_TextureMatrix[1] * gl_MultiTexCoord1).xy;
    materialPosition = p;
    materialWorld = world;
    materialSkyLight = skyLight;
    materialSnowCap = snowCapOf(code);
    materialSnowEligible = snowEligibleOf(code);
}
