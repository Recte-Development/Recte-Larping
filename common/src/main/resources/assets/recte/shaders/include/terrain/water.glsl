// The Realistic Water material for translucent terrain. Declare SceneColor and SceneDepth, copies of the scene
// before translucent terrain, before importing.
#moj_import <recte:terrain/wet.glsl>
#moj_import <recte:terrain/screen.glsl>

vec2 waveSlope(vec2 p, float t) {
    return vec2(.38, .21) * (.5 * cos(dot(p, vec2(.38, .21)) + t * 1.1))
        + vec2(-.27, .46) * (.3 * cos(dot(p, vec2(-.27, .46)) + t * 1.4))
        + vec2(.71, -.53) * (.14 * cos(dot(p, vec2(.71, -.53)) + t * 2.1))
        + vec2(-.93, -.88) * (.06 * cos(dot(p, vec2(-.93, -.88)) + t * 2.9));
}

vec2 ripples(vec2 p, float t, vec2 drift) {
    vec2 moving = p - drift * t;
    float frequency = min(6.0, .35 / max(length(fwidth(p)), .001));
    return vec2(sin(dot(moving, vec2(1.3, .8)) * frequency + t * 1.7),
                cos(dot(moving, vec2(-.7, 1.5)) * frequency - t * 1.1)) * .06;
}

float focusedLight(vec3 p, float t) {
    vec2 q = p.xz * 1.2 + waveSlope(p.xz, t) * .15;
    float a = abs(sin(q.x * 3.7 + sin(q.y * 2.9 + t) * .8));
    float b = abs(sin(q.y * 4.3 + cos(q.x * 3.1 - t * .8) * .8));
    return pow(1.0 - min(a, b), 9.0);
}

// vanilla is the lit, unfogged terrain color, uv the pixel's place on screen, position camera-relative; kind,
// flow, tint and lightColor come from the vertex tags, the vertex color and the lightmap.
vec4 waterMaterial(vec4 vanilla, vec2 uv, vec3 position, int kind, vec2 flow, vec3 tint, vec3 lightColor,
                   vec3 fogColor) {
    if (Modes.z < .5 || Water.x <= 0.0) return vanilla;
    float dist = max(length(position), .001);
    vec3 view = position / dist;
    vec3 face = normalize(cross(dFdx(position), dFdy(position)));
    if (dot(face, view) > 0.0) face = -face;
    bool surface = abs(face.y) > .7;
    bool below = surface && face.y < 0.0;
    vec3 world = position + Camera.xyz;
    float detail = 1.0 - smoothstep(24.0, 96.0, dist);
    float seconds = WindTime.w;
    vec2 drift = kind == 2 ? flow * 1.6 : vec2(.35, .2);
    vec3 normal = face;
    float churn = 0.0;
    if (surface) {
        vec2 tilt = waveSlope(world.xz, seconds) * (.07 * Water.y * (1.0 + Sky.a * .6));
        tilt += ripples(world.xz, seconds, drift) * detail;
        if (Sky.a > .05) tilt += rainNormal(world.xz, seconds) * Sky.a * (1.0 - smoothstep(16.0, 40.0, dist));
        normal = normalize(vec3(-tilt.x, below ? -1.0 : 1.0, -tilt.y));
    } else {
        vec2 q = vec2(dot(world.xz, vec2(face.z, -face.x)) * 5.0, world.y * .7 + seconds * (kind == 3 ? 3.5 : 1.2));
        float streak = noiseField(q) * .65 + noiseField(q * 2.2 + 3.0) * .35;
        normal = normalize(face + vec3(face.z, 0, -face.x) * (noiseField(q) - .5) * .3 * detail);
        churn = kind == 3 ? .12 + .38 * smoothstep(.35, .85, streak) : .12 * smoothstep(.6, .9, streak);
    }
    float depth = texture(SceneDepth, uv).r;
    vec3 bed = depth < 1.0 ? positionAt(uv, depth) : view * 1000.0;
    float thickness = min(max(length(bed) - dist, 0.0), surface ? 10000.0 : 1.0);
    vec2 bend = (ViewProjection * vec4(normal.x, 0, normal.z, 0)).xy;
    vec2 refracted = clamp(uv + bend * .03 * clamp(thickness * .5, 0.0, 1.0) / (1.0 + dist * .04),
        vec2(.001), vec2(.999));
    float bentDepth = texture(SceneDepth, refracted).r;
    vec3 bentBed = bentDepth < 1.0 ? positionAt(refracted, bentDepth) : view * 1000.0;
    if (length(bentBed) < dist) { refracted = uv; bentBed = bed; }
    float bentThickness = min(max(length(bentBed) - dist, 0.0), surface ? 10000.0 : 1.0);
    vec3 transmitted = texture(SceneColor, refracted).rgb;
    vec3 absorption = mix(vec3(.38, .085, .06), (1.0 - tint) * .4 + .03, .2);
    float light = max(max(lightColor.r, lightColor.g), lightColor.b);
    vec3 scatter = mix(vec3(.012, .04, .05), tint * .08, .2) * light * (.25 + .75 * Sun.w);
    vec3 transmission = exp(-absorption * (below || Modes.w > .5 ? min(bentThickness, 4.0) : bentThickness));
    vec3 refraction = transmitted * transmission + scatter * (1.0 - transmission);
    float shallow = exp(-bentThickness * .3) * (1.0 - exp(-bentThickness * 2.5)) * Sun.w * (1.0 - Sky.a) * detail;
    if (WaterFlags.y > .5 && surface && !below) {
        refraction += vec3(1, .97, .9) * dot(transmitted, vec3(.3, .5, .2)) * transmission
            * focusedLight(bentBed + Camera.xyz, seconds) * shallow * .55;
    }
    vec3 direction = reflect(view, normal);
    float cosine = clamp(dot(normal, -view), 0.0, 1.0);
    float fresnel = .02 + .98 * pow(1.0 - cosine, 5.0);
    vec3 reflection = skyMirror(vec3(direction.x, abs(direction.y), direction.z), light, fogColor);
    if (below) {
        // Total internal reflection past the critical angle of water.
        float exitAngle = 1.769 * (1.0 - cosine * cosine);
        fresnel = exitAngle >= 1.0 ? 1.0 : .02 + .98 * pow(1.0 - sqrt(1.0 - exitAngle), 5.0);
        reflection = scatter * .9;
        refraction = transmitted;
    } else if (Water.z > .5 && detail > 0.0 && fresnel > .04) {
        float confidence;
        vec3 hit = reflectedWorld(position + normal * .03, direction, confidence);
        reflection = mix(reflection, hit * .92, confidence);
    }
    vec3 result = mix(refraction, reflection, clamp(fresnel, 0.0, 1.0));
    if (!below) {
        float sun = max(dot(direction, normalize(Sun.xyz)), 0.0);
        result += vec3(1, .95, .85) * (pow(sun, 700.0) * 9.0 + pow(sun, 45.0) * .12) * Sun.w * light;
    }
    if (WaterFlags.x > .5) {
        if (surface && !below && depth < 1.0) {
            float reach = kind == 2 ? .25 + .2 * Water.y : .06;
            float edge = 1.0 - smoothstep(0.0, reach, thickness * abs(view.y));
            float broken = noiseField(world.xz * 4.0 - drift * seconds * .8) * .6
                + noiseField(world.xz * 9.3 + seconds * .4) * .4;
            churn = max(churn, smoothstep(.5, .85, broken * .6 + edge * .5) * edge * detail * (kind == 2 ? .7 : .25));
        }
        result = mix(result, vec3(.86, .9, .92) * light * (.25 + .75 * Sun.w), churn);
        fresnel = max(fresnel, churn);
    }
    vec3 behind = texture(SceneColor, uv).rgb;
    result = mix(mix(behind, vanilla.rgb, vanilla.a), result, Water.x);
    // Blended over the scene, the output reproduces result: what of the scene still shows goes into alpha.
    float remaining = below ? 0.0 : dot(exp(-absorption * min(bentThickness, 8.0)), vec3(.33333))
        * (1.0 - fresnel) * .9 * Water.x + (1.0 - vanilla.a) * (1.0 - Water.x);
    float alpha = 1.0 - remaining;
    return vec4(clamp((result - behind * remaining) / max(alpha, .001), 0.0, 1.0), alpha);
}
