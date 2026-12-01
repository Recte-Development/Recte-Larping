// The full-screen passes of the terrain materials, for every version. Declare SceneColor and SceneDepth before
// importing; each returns the color to write over the scene.
#moj_import <recte:terrain/wet.glsl>
#moj_import <recte:terrain/screen.glsl>

// Wet Ground's world reflections: terrain marked puddle pixels by writing an alpha of .25 to .45.
vec4 wetReflection(vec2 uv) {
    vec4 scene = texture(SceneColor, uv);
    float depth = texture(SceneDepth, uv).r;
    if (scene.a < .249 || scene.a > .451 || depth >= 1.0) return vec4(scene.rgb, 1);
    vec3 position = positionAt(uv, depth);
    float dist = length(position);
    float mask = clamp((.45 - scene.a) * 5.0, 0.0, 1.0);
    vec2 rings = Wet.z > 0.0
        ? rainNormal(position.xz + Camera.xz, WindTime.w) * Wet.z * (1.0 - smoothstep(18.0, 40.0, dist)) : vec2(0);
    vec3 normal = normalize(vec3(rings.x, 1, rings.y));
    vec3 direction = reflect(normalize(position), normal);
    float confidence;
    vec3 mirror = reflectedWorld(position + normal * .04, direction, confidence);
    // Camera.w is the wetness: a stronger base reflectance turns puddles into mirrors.
    float reflectance = mix(.03, .2, Camera.w);
    float fresnel = reflectance + (1.0 - reflectance) * pow(1.0 - max(dot(normal, normalize(-position)), 0.0), 5.0);
    float amount = min(1.0, mask * Wet.y * fresnel * (1.0 + .6 * Camera.w)) * confidence
        * (1.0 - smoothstep(70.0, 140.0, dist));
    return vec4(mix(scene.rgb, mirror * mix(.92, 1.0, Camera.w), amount), 1);
}

// Realistic Water's Underwater grade: clear absorption with distance, caustics on what the camera sees and light
// shafts toward the sun.
vec4 underwaterGrade(vec2 uv) {
    vec3 original = texture(SceneColor, uv).rgb;
    float depth = texture(SceneDepth, uv).r;
    vec3 position = positionAt(uv, min(depth, 1.0 - 1e-5));
    float dist = min(length(position), 48.0);
    vec3 attenuation = exp(-vec3(.09, .025, .016) * dist);
    vec3 tint = vec3(.025, .11, .14);
    vec3 result = original * attenuation + tint * (1.0 - attenuation);
    if (WaterFlags.y > .5 && depth < 1.0) {
        vec2 p = (position.xz + Camera.xz) * 1.2;
        float light = pow(1.0 - min(abs(sin(p.x * 3.7 + sin(p.y * 2.9 + WindTime.w) * .8)),
            abs(sin(p.y * 4.3 + cos(p.x * 3.1 - WindTime.w * .8) * .8))), 9.0);
        result += original * attenuation * light * Sun.w * .25;
    }
    vec3 ray = normalize(position);
    float shaft = pow(max(dot(ray, normalize(Sun.xyz)), 0.0), 10.0);
    float bands = .65 + .35 * sin(atan(ray.x, ray.z) * 48.0 + WindTime.w * .25);
    result += vec3(.14, .23, .2) * shaft * bands * (1.0 - exp(-dist * .09)) * Sun.w;
    return vec4(mix(original, result, Water.x), 1);
}
