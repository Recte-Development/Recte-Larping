// Volumetric water draws its droplets as sphere impostors into a mask, a normal and coverage with their own depth;
// droplet_composite.glsl then turns the mask into one smoothed liquid surface.

// The camera ray through uv hits the droplet (camera-relative center, radius in w): returns the camera-facing
// normal packed into a color, and the hit's window depth in depth; zero alpha when the ray misses.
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
