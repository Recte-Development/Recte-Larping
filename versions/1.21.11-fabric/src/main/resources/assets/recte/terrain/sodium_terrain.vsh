// Waving Foliage, Wet Ground and Snow Ground for Sodium 0.8 chunk terrain. SodiumTerrain resolves its imports and
// inserts this ahead of Sodium's own vertex main(), renamed recte_sodium_main(); it is never compiled on its own.
#moj_import <recte:terrain/material.glsl>
#moj_import <recte:terrain/vertex.glsl>
#moj_import <recte:terrain/snow.glsl>

out vec3 recte_position;
out vec3 recte_base;
out float recte_sky;
out vec3 recte_light;
out float recte_snow_cap;
out float recte_snow_eligible;

void recte_sodium_main();

void main() {
    recte_sodium_main();
    // Sodium keeps the decoded vertex in globals; rebuild its camera-relative position from them.
    vec3 position = _vert_position + u_RegionOffset + _get_draw_translation(_draw_id);
    recte_base = position;
    vec3 world = position + CameraWorld.xyz;
    // Sodium stores sky light as the vanilla 0-240 lightmap value plus 8.
    recte_sky = max(_vert_tex_light_coord.y * 256.0 - 8.0, 0.0) / 240.0;
    vec4 lightmap = texture(u_LightTex, _vert_tex_light_coord);
    recte_light = lightmap.rgb;
    // The Sodium mesh hook writes the material codes into vertex alpha.
    int code = int(round(_vert_color.a * 255.0));
    if (isTagged(code)) v_Color.a = lightmap.a;
    recte_snow_cap = snowCapOf(code);
    recte_snow_eligible = snowEligibleOf(code);
    vec3 offset = foliageOffset(code, world);
    if (code == 252 && Snow.x > 0.0) {
        offset.y += snowDisplacement(world, recte_base, smoothstep(.92, .99, recte_sky), true);
    }
    if (offset != vec3(0)) {
        position += offset;
        gl_Position = u_ProjectionMatrix * u_ModelViewMatrix * vec4(position, 1.0);
    }
    recte_position = position;
}
