// Wet Ground and Snow Ground for Sodium 0.8 chunk terrain. SodiumTerrain resolves its imports, inserts this ahead
// of Sodium's own fragment main(), renamed recte_sodium_main(), and routes Sodium's unfogged color through
// recte_terrain(). It is never compiled on its own.
#moj_import <recte:terrain/material.glsl>
#moj_import <recte:terrain/snow.glsl>
#moj_import <recte:terrain/wet.glsl>

in vec3 recte_position;
in vec3 recte_base;
in float recte_sky;
in vec3 recte_light;
in float recte_snow_cap;
in float recte_snow_eligible;
float recte_mirror = 0.0;

vec4 recte_terrain(vec4 color) {
    vec3 world = recte_position + CameraWorld.xyz;
    // Sodium's cylindrical fog distance, rebuilt here because v_FragDistance is written only with fog.
    float cylindrical = max(length(recte_position.xz), abs(recte_position.y));
    recte_mirror = wetSurface(color, recte_position, world, recte_sky, v_Color, u_FogColor.rgb, u_RenderFog,
        cylindrical);
    // Snow covers the wet mirror mask, as in the vanilla terrain material.
    vec3 face = normalize(cross(dFdx(recte_position), dFdy(recte_position)));
    if (dot(face, recte_position) > 0.0) face = -face;
    float footprint = max(length(dFdx(recte_position.xz)), length(dFdy(recte_position.xz)));
    recte_mirror *= 1.0 - snowSurface(color, recte_position, recte_base, world, recte_sky, recte_snow_cap,
        recte_snow_eligible, recte_light, face, footprint);
    return color;
}

void recte_sodium_main();

void main() {
    recte_sodium_main();
    if (Modes.y > .5 && recte_mirror > .02) fragColor.a = .25 + .2 * (1.0 - clamp(recte_mirror, 0.0, 1.0));
}
