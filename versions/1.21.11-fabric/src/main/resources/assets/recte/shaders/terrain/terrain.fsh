#version 330
#moj_import <minecraft:fog.glsl>
#moj_import <minecraft:globals.glsl>
#moj_import <minecraft:chunksection.glsl>
#moj_import <recte:terrain/material.glsl>
#moj_import <recte:terrain/wet.glsl>
#moj_import <recte:terrain/snow.glsl>

uniform sampler2D Sampler0;

in float sphericalVertexDistance;
in float cylindricalVertexDistance;
in vec4 vertexColor;
in vec2 texCoord0;
in vec3 materialPosition;
in vec3 materialWorld;
in vec3 materialBasePosition;
in float materialSkyLight;
in float materialSnowCap;
in float materialSnowEligible;
in vec3 materialLight;

out vec4 fragColor;

// Vanilla's terrain sampling, unchanged.
vec4 sampleNearest(sampler2D source, vec2 uv, vec2 pixelSize, vec2 du, vec2 dv, vec2 texelScreenSize) {
    vec2 uvTexelCoords = uv / pixelSize;
    vec2 texelCenter = round(uvTexelCoords) - 0.5f;
    vec2 texelOffset = uvTexelCoords - texelCenter;
    texelOffset = (texelOffset - 0.5f) * pixelSize / texelScreenSize + 0.5f;
    texelOffset = clamp(texelOffset, 0.0f, 1.0f);
    uv = (texelCenter + texelOffset) * pixelSize;
    return textureGrad(source, uv, du, dv);
}

vec4 sampleNearest(sampler2D source, vec2 uv, vec2 pixelSize) {
    vec2 du = dFdx(uv);
    vec2 dv = dFdy(uv);
    vec2 texelScreenSize = sqrt(du * du + dv * dv);
    return sampleNearest(source, uv, pixelSize, du, dv, texelScreenSize);
}

vec4 sampleRGSS(sampler2D source, vec2 uv, vec2 pixelSize) {
    vec2 du = dFdx(uv);
    vec2 dv = dFdy(uv);
    vec2 texelScreenSize = sqrt(du * du + dv * dv);
    float maxTexelSize = max(texelScreenSize.x, texelScreenSize.y);
    float minPixelSize = min(pixelSize.x, pixelSize.y);
    float blendFactor = smoothstep(minPixelSize, minPixelSize * 2.0, maxTexelSize);
    float duLength = length(du);
    float dvLength = length(dv);
    float effectiveDerivative = sqrt(min(duLength, dvLength) * max(duLength, dvLength));
    float mipLevelExact = max(0.0, log2(effectiveDerivative / minPixelSize));
    float mipLevelLow = floor(mipLevelExact);
    float mipLevelHigh = mipLevelLow + 1.0;
    float mipBlend = fract(mipLevelExact);
    const vec2 offsets[4] = vec2[](vec2(0.125, 0.375), vec2(-0.125, -0.375), vec2(0.375, -0.125), vec2(-0.375, 0.125));
    vec4 rgssColorLow = vec4(0.0);
    vec4 rgssColorHigh = vec4(0.0);
    for (int i = 0; i < 4; ++i) {
        vec2 sampleUV = uv + offsets[i] * pixelSize;
        rgssColorLow += textureLod(source, sampleUV, mipLevelLow);
        rgssColorHigh += textureLod(source, sampleUV, mipLevelHigh);
    }
    vec4 rgssColor = mix(rgssColorLow * 0.25, rgssColorHigh * 0.25, mipBlend);
    vec4 nearestColor = sampleNearest(source, uv, pixelSize, du, dv, texelScreenSize);
    return mix(nearestColor, rgssColor, blendFactor);
}

vec4 terrainSample() {
    return UseRgss == 1 ? sampleRGSS(Sampler0, texCoord0, 1.0 / TextureSize) : sampleNearest(Sampler0, texCoord0, 1.0 / TextureSize);
}

#ifdef RECTE_WATER
flat in int waterKind;
flat in vec2 waterFlow;
in vec3 waterTint;
in vec3 waterLight;
uniform sampler2D SceneColor;
uniform sampler2D SceneDepth;
#moj_import <recte:terrain/water.glsl>
#endif

void main() {
    vec4 color = terrainSample() * vertexColor;
#ifdef ALPHA_CUTOUT
    if (color.a < ALPHA_CUTOUT) discard;
#endif
    float mirror = 0.0;
#ifdef RECTE_WATER
    if (waterKind == 4) discard;
    if (waterKind != 0) {
        vec2 uv = gl_FragCoord.xy / vec2(textureSize(SceneColor, 0));
        color = waterMaterial(color, uv, materialPosition, waterKind, waterFlow, waterTint, waterLight, FogColor.rgb);
    }
#else
    mirror = wetSurface(color, materialPosition, materialWorld, materialSkyLight, vertexColor, FogColor.rgb,
        vec2(FogRenderDistanceStart, FogRenderDistanceEnd), cylindricalVertexDistance);
    vec3 face = normalize(cross(dFdx(materialPosition), dFdy(materialPosition)));
    if (dot(face, materialPosition) > 0.0) face = -face;
    float footprint = max(length(dFdx(materialWorld.xz)), length(dFdy(materialWorld.xz)));
    mirror *= 1.0 - snowSurface(color, materialPosition, materialBasePosition, materialWorld, materialSkyLight,
        materialSnowCap, materialSnowEligible, materialLight, face, footprint);
#endif
    color = mix(FogColor * vec4(1, 1, 1, color.a), color, ChunkVisibility);
    fragColor = apply_fog(color, sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart,
        FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
#ifndef RECTE_WATER
    // Marks puddle pixels for the wet reflection pass, which writes the alpha back to 1.
    if (Modes.y > .5 && mirror > .02) fragColor.a = .25 + .2 * (1.0 - clamp(mirror, 0.0, 1.0));
#endif
}
