#version 330
#moj_import <minecraft:fog.glsl>
#moj_import <minecraft:globals.glsl>
#moj_import <minecraft:chunksection.glsl>
#moj_import <minecraft:projection.glsl>
#moj_import <recte:terrain/material.glsl>
#moj_import <recte:terrain/vertex.glsl>
#moj_import <recte:terrain/snow.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;

uniform sampler2D Sampler2;

out float sphericalVertexDistance;
out float cylindricalVertexDistance;
out vec4 vertexColor;
out vec2 texCoord0;
out vec3 materialPosition;
out vec3 materialWorld;
out vec3 materialBasePosition;
out float materialSkyLight;
out float materialSnowCap;
out float materialSnowEligible;
out vec3 materialLight;
#ifdef RECTE_WATER
flat out int waterKind;
flat out vec2 waterFlow;
out vec3 waterTint;
out vec3 waterLight;
#endif

vec4 sampleLightmap(sampler2D lightMap, ivec2 uv) {
    return texture(lightMap, clamp((uv / 256.0) + 0.5 / 16.0, vec2(0.5 / 16.0), vec2(15.5 / 16.0)));
}

void main() {
    vec3 p = Position + (ChunkPosition - CameraBlockPos) + CameraOffset;
    materialBasePosition = p;
    vec3 world = Position + vec3(ChunkPosition);
    vec4 color = Color;
    int code = int(round(Color.a * 255.0));
#ifdef RECTE_WATER
    waterKind = waterKindOf(code);
    waterFlow = waterFlowOf(code);
    if (waterKind != 0) {
        color.a = 1.0;
        p.y += waterWave(waterKind, fract(Position.y), p.xz);
    }
    waterTint = color.rgb;
    waterLight = sampleLightmap(Sampler2, UV2).rgb;
#else
    if (isTagged(code)) color.a = 1.0;
    p += foliageOffset(code, world);
    if (code == 252 && Snow.x > 0.0) {
        float exposed = smoothstep(.92, .99, float(UV2.y) / 240.0);
        p.y += snowDisplacement(world, materialBasePosition, exposed, true);
    }
#endif
    materialSnowCap = snowCapOf(code);
    materialSnowEligible = snowEligibleOf(code);
    materialLight = sampleLightmap(Sampler2, UV2).rgb;
    gl_Position = ProjMat * ModelViewMat * vec4(p, 1);
    sphericalVertexDistance = fog_spherical_distance(p);
    cylindricalVertexDistance = fog_cylindrical_distance(p);
    vertexColor = color * sampleLightmap(Sampler2, UV2);
    texCoord0 = UV0;
    materialPosition = p;
    materialWorld = world;
    materialSkyLight = float(UV2.y) / 240.0;
}
