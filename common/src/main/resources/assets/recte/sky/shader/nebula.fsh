// Adapted from a CC0 shader; original field math retained, lattice hash replaced.
#define uTime SkyTimeResolution.x
#define uResolution SkyTimeResolution.yz
#define uColor SkyColorAlpha.rgb
#define uAlpha SkyColorAlpha.a
#define uSpeed SkyMotion.x
#define uScale SkyMotion.y
#define uIntensity SkyMotion.z
#define uCameraDir SkyCamera.xy
#define uFov SkyCamera.z

mat3 rotX(float a) {
    float c = cos(a), s = sin(a);
    return mat3(1.0, 0.0, 0.0,
                0.0,   c,   s,
                0.0,  -s,   c);
}
mat3 rotY(float a) {
    float c = cos(a), s = sin(a);
    return mat3(  c, 0.0,   s,
                0.0, 1.0, 0.0,
                 -s, 0.0,   c);
}

// Value noise lattice from noise.png. G holds R shifted by
// (37, 17) texels, the step between neighboring z slices, so one bilinear fetch with smoothstep
// weights returns both slices. Cells wrap to the 256-texel period before use, so coordinates stay
// exact however far the drifting noise travels. Eight integer hashes per call cost weak GPUs most
// of their frame time.
uniform sampler2D SkyNoise;

// Smooth value noise
float noise(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    vec2 cell = mod(i.xy + vec2(37.0, 17.0) * mod(i.z, 256.0), 256.0);
    vec2 slices = textureLod(SkyNoise, (cell + f.xy + 0.5) / 256.0, 0.0).rg;
    return mix(slices.x, slices.y, f.z);
}

// Fractal Brownian Motion - layered noise for gas cloud depth
float fbm(vec3 p) {
    float v = 0.0;
    float a = 0.5;
    vec3 shift = vec3(100.0);
    for (int i = 0; i < 5; i++) {
        v += a * noise(p);
        p = p * 2.0 + shift;
        a *= 0.5;
    }
    return v;
}

void main() {
    vec2 uv = gl_FragCoord.xy / uResolution.xy;
    vec2 sp = uv * 2.0 - 1.0;
    float aspect = uResolution.x / uResolution.y;

    float tanV = tan(radians(uFov) * 0.5);
    vec3 rayV = normalize(vec3(-sp.x * tanV * aspect, sp.y * tanV, 1.0));
    vec3 rayW = rotY(uCameraDir.x) * rotX(uCameraDir.y) * rayV;

    float t = uTime * uSpeed * 0.15;
    vec3 p = rayW * uScale;

    // Swirling displacement
    float swirl = t * 0.4;
    mat3 rot = mat3(cos(swirl), 0.0, sin(swirl),
                    0.0,        1.0, 0.0,
                   -sin(swirl), 0.0, cos(swirl));
    p = rot * p;

    // Layer multiple fbm samples for volumetric depth
    float n1 = fbm(p + vec3(0.0, 0.0, t));
    float n2 = fbm(p * 0.7 + vec3(t * 0.3, -t * 0.2, 0.0));
    float n3 = fbm(p * 1.4 + vec3(-t * 0.15, t * 0.1, t * 0.25));

    float cloud = n1 * 0.5 + n2 * 0.35 + n3 * 0.15;

    // Ethereal glow with pow curve
    float glow = pow(cloud, 2.5) * 3.0;
    glow *= (uIntensity * 100.0);

    // Subtle color variation across the nebula
    vec3 color = uColor * glow;
    color += uColor * 0.6 * pow(n2, 3.0);
    color += uColor * vec3(0.8, 0.6, 1.0) * pow(n3, 4.0) * 0.4;

    fragColor = vec4(color, uAlpha);
}
