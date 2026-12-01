// Crystal View model styles (Prismatic, Electric, Inferno): a shaded shell over the vanilla crystal's cubes. The
// header defines SKIN_UV (0..1 across a face), SKIN_LAYER (0 outer glass, 1 inner glass, 2 cube), SKIN_K (shell
// strength), SKIN_SEED and SKIN_WORLD_Y.
uniform sampler2D Sampler0;

VARYING vec3 vPos;
VARYING vec2 vUV;
VARYING vec4 vColor;
VARYING vec2 vAux;

#define uTime CrystalA.w
#define uA CrystalA.rgb
#define uB CrystalB.rgb

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

float vnoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash12(i), hash12(i + vec2(1.0, 0.0)), f.x),
               mix(hash12(i + vec2(0.0, 1.0)), hash12(i + vec2(1.0, 1.0)), f.x), f.y);
}

float fall(float e, float k) {
    float x = max(1.0 - e * k, 0.0);
    return x * x;
}

float p8(float x) {
    x *= x;
    x *= x;
    return x * x;
}

void main() {
    vec4 texel = texture(Sampler0, vUV);
    if (texel.a < 0.1) {
        discard;
    }
    vec2 uv = SKIN_UV;
    float cube = SKIN_LAYER;
    float seed = SKIN_SEED;
    float lum = dot(texel.rgb, vec3(0.299, 0.587, 0.114));
    float k = SKIN_K;
    float e = min(min(uv.x, 1.0 - uv.x), min(uv.y, 1.0 - uv.y));
    vec3 tint = mix(uA, uB, cube * 0.5);
    vec3 base;
    float amt;
    vec3 glow;

#if CRYSTAL_VARIANT == 0
    float hu = uv.x * 0.5 + uv.y * 0.35 + cube * 0.21 + uTime * 0.15 + seed;
    vec3 rb = 0.5 + 0.5 * cos(6.2831 * (hu + vec3(0.0, 0.33, 0.67)));
    base = mix(rb, uA, 0.25) * (0.4 + 0.8 * lum);
    amt = 0.6;
    glow = rb * fall(e, 10.0) * 0.5 + vec3(1.0) * p8(0.5 + 0.5 * sin(hu * 12.0)) * 0.25;
#elif CRYSTAL_VARIANT == 1
    float step12 = floor(uTime * 12.0);
    float n1 = vnoise(vec2(uv.x * 4.0 + step12 * 1.7, cube * 3.0 + seed * 9.0));
    float n2 = vnoise(vec2(uv.y * 4.0 - step12 * 2.3, cube * 5.0 + seed * 4.0 + 11.0));
    float bolt = fall(abs(uv.y - 0.5 - (n1 - 0.5) * 0.7), 25.0) + fall(abs(uv.x - 0.5 - (n2 - 0.5) * 0.7), 30.0) * 0.6;
    float flash = step(0.55, hash12(vec2(step12, seed * 7.0 + cube)));
    base = tint * (0.25 + 0.8 * lum);
    amt = 0.55;
    glow = mix(uA, vec3(1.0), 0.6) * bolt * (0.8 + 1.2 * flash) + uA * fall(e, 10.0) * 0.35;
#else
    float wy = SKIN_WORLD_Y;
    float fl = vnoise(vec2(uv.x * 3.0 + cube * 4.1 + seed * 7.0, wy * 3.0 - uTime * 2.2)) * 0.67
            + vnoise(vec2(uv.x * 6.0 + 1.3, wy * 6.0 - uTime * 3.4)) * 0.33;
    float heat = smoothstep(0.25, 0.85, fl);
    vec3 fire = mix(mix(vec3(0.55, 0.04, 0.02), vec3(1.0, 0.42, 0.05), heat), vec3(1.0, 0.92, 0.55), heat * heat * heat);
    fire = mix(fire, uA, 0.1);
    base = fire * (0.30 + 0.80 * lum);
    amt = 0.85;
    glow = fire * (heat * heat) * 1.1;
#endif

    float ka = k * texel.a;
    float a = amt * ka;
    vec3 rgb = base * a + glow * ka;
    if (a < 0.002 && max(rgb.r, max(rgb.g, rgb.b)) < 0.002) {
        discard;
    }
    fragColor = vec4(rgb, a);
}
