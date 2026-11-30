// Wet Ground and Snow Ground for Sodium 0.8 chunk terrain. SodiumTerrain resolves its imports and inserts this
// ahead of Sodium's own vertex main(), renamed recte_sodium_main(); it is never compiled on its own.
#moj_import <recte:terrain/material.glsl>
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
    // Sodium stores sky light as the vanilla 0-240 lightmap value plus 8.
    recte_sky = max(_vert_tex_light_coord.y * 256.0 - 8.0, 0.0) / 240.0;
    vec4 lightmap = texture(u_LightTex, _vert_tex_light_coord);
    recte_light = lightmap.rgb;
    // Snow Ground's Sodium mesh hook writes the snow codes into vertex alpha.
    int code = int(round(_vert_color.a * 255.0));
    bool snow = code == 249 || code == 251 || code == 252;
    recte_snow_cap = code == 252 || code == 249 ? 1.0 : 0.0;
    recte_snow_eligible = snow ? 1.0 : 0.0;
    if (snow) v_Color.a = lightmap.a;
    if (code == 252 && Snow.x > 0.0) {
        float exposed = smoothstep(.92, .99, recte_sky);
        position.y += snowDisplacement(position + CameraWorld.xyz, recte_base, exposed, true);
        gl_Position = u_ProjectionMatrix * u_ModelViewMatrix * vec4(position, 1.0);
    }
    recte_position = position;
}
