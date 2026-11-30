// Volumetric water: droplets are drawn as sphere impostors into a mask (normal and coverage) with their own depth,
// then composited as one smoothed liquid surface. Declare SceneColor and SceneDepth, and for the composite
// DropletMask and DropletDepth, before importing.
#moj_import <recte:terrain/screen.glsl>

// The camera ray through uv hits the droplet (camera-relative center, radius in w): returns the camera-facing
// normal packed into a color, and the hit's window depth in depth; discard when the ray misses.
vec4 dropletSurface(vec4 droplet, vec2 uv, out float depth) {
    vec4 nearPoint = InverseViewProjection * vec4(uv * 2.0 - 1.0, 1, 1);
    vec3 ray = normalize(nearPoint.xyz / nearPoint.w);
    float along = dot(ray, droplet.xyz);
    float discriminant = along * along - dot(droplet.xyz, droplet.xyz) + droplet.w * droplet.w;
    depth = 1.0;
    if (discriminant <= 0.0) return vec4(0);
    float dist = along - sqrt(discriminant);
    if (dist <= .01) return vec4(0);
    vec3 position = ray * dist;
    vec3 normal = normalize(position - droplet.xyz);
    vec4 clip = ViewProjection * vec4(position, 1);
    float z = clip.z / clip.w;
    depth = WaterFlags.w > .5 ? z : z * .5 + .5;
    return vec4(normal * .5 + .5, 1);
}

// A bilateral blur of droplet distances, so neighboring spheres read as one surface.
float smoothSurface(vec2 uv, float reference, vec2 texel) {
    float sum = 0.0, weight = 0.0;
    for (int y = -3; y <= 3; y++) for (int x = -3; x <= 3; x++) {
        vec2 sampleUv = uv + vec2(x, y) * texel;
        if (texture(DropletMask, sampleUv).a < .5) continue;
        float dist = length(positionAt(sampleUv, texture(DropletDepth, sampleUv).r));
        float spatial = exp(-float(x * x + y * y) * .16);
        float range = exp(-abs(dist - reference) * 22.0);
        float w = spatial * range;
        sum += dist * w;
        weight += w;
    }
    return weight > 0.0 ? sum / weight : reference;
}

vec4 dropletComposite(vec2 uv, vec2 texel) {
    vec3 scene = texture(SceneColor, uv).rgb;
    if (texture(DropletMask, uv).a < .5) return vec4(scene, 1);
    float depth = texture(DropletDepth, uv).r;
    vec3 center = positionAt(uv, depth);
    float dist = smoothSurface(uv, length(center), texel);
    vec3 position = normalize(center) * dist;
    vec3 normal = normalize(cross(dFdx(position), dFdy(position)));
    if (dot(normal, position) > 0.0) normal = -normal;
    // Silhouettes use the sphere's own normal where derivatives cross uncovered background.
    if (abs(fwidth(dist)) > .25) normal = normalize(texture(DropletMask, uv).rgb * 2.0 - 1.0);
    vec3 view = normalize(position);
    vec3 reflected = reflect(view, normal);
    float fresnel = .02 + .98 * pow(1.0 - clamp(dot(normal, -view), 0.0, 1.0), 5.0);
    vec3 sky = mix(vec3(.12, .17, .2), Sky.rgb, smoothstep(0.0, .5, reflected.y));
    sky = mix(sky, vec3(.65, .7, .75), Sky.a * .8);
    if (Water.z > .5) {
        float confidence;
        vec3 hit = reflectedWorld(position + normal * .02, reflected, confidence);
        sky = mix(sky, hit * .92, confidence);
    }
    vec2 bend = (ViewProjection * vec4(normal, 0)).xy;
    vec2 refracted = clamp(uv + bend * .012 / (1.0 + dist * .04), vec2(.001), vec2(.999));
    if (length(positionAt(refracted, texture(SceneDepth, refracted).r)) < dist) refracted = uv;
    vec3 below = texture(SceneColor, refracted).rgb;
    vec3 transmission = exp(-vec3(.38, .085, .06) * .22);
    vec3 result = mix(below * transmission + vec3(.012, .04, .05) * (1.0 - transmission), sky, fresnel);
    float sun = max(dot(reflected, normalize(Sun.xyz)), 0.0);
    result += vec3(1, .95, .85) * (pow(sun, 700.0) * 9.0 + pow(sun, 45.0) * .12) * Sun.w;
    return vec4(mix(scene, result, Water.x), 1);
}
