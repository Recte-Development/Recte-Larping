// Screen-space reconstruction and ray marching against a copy of the scene, for the water material and the wet
// reflection, underwater and droplet passes. Declare SceneColor and SceneDepth before importing; the depth is
// standard OpenGL depth, cleared to one.

vec3 positionAt(vec2 uv, float depth) {
    float z = WaterFlags.w > .5 ? depth : depth * 2.0 - 1.0;
    vec4 p = InverseViewProjection * vec4(uv * 2.0 - 1.0, z, 1);
    return p.xyz / max(abs(p.w), 1e-7) * sign(p.w);
}

// Marches from a camera-relative origin and returns the scene color the ray meets, with how much to trust it.
vec3 reflectedWorld(vec3 origin, vec3 direction, out float confidence) {
    confidence = 0.0;
    vec3 result = vec3(0);
    float previous = .08;
    for (int i = 0; i < 32; i++) {
        float travel = .12 + float(i) * .22 + float(i * i) * .12;
        vec3 p = origin + direction * travel;
        vec4 clip = ViewProjection * vec4(p, 1);
        if (clip.w <= .01) break;
        vec3 ndc = clip.xyz / clip.w;
        vec2 uv = ndc.xy * .5 + .5;
        if (any(lessThan(uv, vec2(.001))) || any(greaterThan(uv, vec2(.999)))) break;
        float sceneDepth = texture(SceneDepth, uv).r;
        float rayDepth = WaterFlags.w > .5 ? ndc.z : ndc.z * .5 + .5;
        if (sceneDepth < 1.0 && rayDepth > sceneDepth) {
            float low = previous, high = travel;
            for (int refine = 0; refine < 4; refine++) {
                float middle = (low + high) * .5;
                vec4 c = ViewProjection * vec4(origin + direction * middle, 1);
                vec3 n = c.xyz / c.w;
                vec2 s = n.xy * .5 + .5;
                float d = texture(SceneDepth, s).r;
                float r = WaterFlags.w > .5 ? n.z : n.z * .5 + .5;
                if (d < 1.0 && r > d) { high = middle; uv = s; sceneDepth = d; }
                else low = middle;
            }
            float separation = length(origin + direction * high) - length(positionAt(uv, sceneDepth));
            if (separation > clamp((travel - previous) * 1.6, .4, 4.0)) { previous = travel; continue; }
            vec2 edge = min(uv, 1.0 - uv);
            confidence = smoothstep(0.0, .08, min(edge.x, edge.y)) * (1.0 - smoothstep(70.0, 140.0, travel));
            result = texture(SceneColor, uv).rgb;
            break;
        }
        previous = travel;
    }
    return result;
}
