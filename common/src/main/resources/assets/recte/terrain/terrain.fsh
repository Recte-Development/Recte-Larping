#version 120
// Chunk terrain with the materials. Lighting, alpha cutoff and fog follow the fixed-function state the layer was
// set up with; Java passes the parts GLSL 1.20 cannot read.
#define texture texture2D
#moj_import "material.glsl"
#moj_import <recte:terrain/wet.glsl>
#moj_import <recte:terrain/snow.glsl>

uniform sampler2D Sampler0;
uniform sampler2D Lightmap;
// Fragments at or below this alpha are discarded; -1 while the layer has no alpha test.
uniform float AlphaCutoff;
// GL_LINEAR, GL_EXP or GL_EXP2, or 0 while fog is off.
uniform int FogMode;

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
uniform sampler2D SceneColor;
uniform sampler2D SceneDepth;
uniform vec2 ScreenSize;
#moj_import <recte:terrain/vertex.glsl>
#moj_import <recte:terrain/water.glsl>
#endif

vec4 applyFog(vec4 color) {
    if (FogMode == 0) return color;
    // Radial distance, as vanilla asks drivers with NV_fog_distance for.
    float dist = length(eyePosition);
    float visibility;
    if (FogMode == 2048) {
        visibility = exp(-gl_Fog.density * dist);
    } else if (FogMode == 2049) {
        visibility = exp(-pow(gl_Fog.density * dist, 2.0));
    } else {
        visibility = (gl_Fog.end - dist) * gl_Fog.scale;
    }
    return vec4(mix(gl_Fog.color.rgb, color.rgb, clamp(visibility, 0.0, 1.0)), color.a);
}

void main() {
    vec4 light = texture2D(Lightmap, lightCoord);
    vec4 lit = vertexColor * light;
    vec4 color = texture2D(Sampler0, texCoord0) * lit;
    if (color.a <= AlphaCutoff) discard;
    float mirror = 0.0;
#ifdef RECTE_WATER
    int code = int(waterCode + 0.5);
    int kind = waterKindOf(code);
    if (kind == 4) discard;
    if (kind != 0) {
        color = waterMaterial(color, gl_FragCoord.xy / ScreenSize, materialPosition, kind, waterFlowOf(code),
            vertexColor.rgb, light.rgb, gl_Fog.color.rgb);
    }
#else
    float cylindrical = max(length(materialPosition.xz), abs(materialPosition.y));
    mirror = wetSurface(color, materialPosition, materialWorld, materialSkyLight, lit, gl_Fog.color.rgb,
        vec2(gl_Fog.start, gl_Fog.end), cylindrical);
    vec3 face = normalize(cross(dFdx(materialPosition), dFdy(materialPosition)));
    if (dot(face, materialPosition) > 0.0) face = -face;
    float footprint = max(length(dFdx(materialWorld.xz)), length(dFdy(materialWorld.xz)));
    mirror *= 1.0 - snowSurface(color, materialPosition, materialBasePosition, materialWorld, materialSkyLight,
        materialSnowCap, materialSnowEligible, light.rgb, face, footprint);
#endif
    gl_FragColor = applyFog(color);
#ifndef RECTE_WATER
    // Marks puddle pixels for the wet reflection pass, which writes the alpha back to 1.
    if (Modes.y > .5 && mirror > .02) gl_FragColor.a = .25 + .2 * (1.0 - clamp(mirror, 0.0, 1.0));
#endif
}
