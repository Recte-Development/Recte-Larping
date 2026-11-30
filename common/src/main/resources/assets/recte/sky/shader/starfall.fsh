// Adapted from a CC0 shader; original field math retained.
#define uTime SkyTimeResolution.x
#define uResolution SkyTimeResolution.yz
#define uColor SkyColorAlpha.rgb
#define uAlpha SkyColorAlpha.a
#define uSpeed SkyMotion.x
#define uScale SkyMotion.y
#define uIntensity SkyMotion.z
#define uCameraDir SkyCamera.xy
#define uFov SkyCamera.z

const mat2 ROT = mat2(0.80, 0.60, -0.60, 0.80);
const float TAU = 6.28318530718;
const float PI = 3.14159265359;
const int METEORS = 12;

mat3 rotX(float a) {
    float c = cos(a), s = sin(a);
    return mat3(1.0, 0.0, 0.0, 0.0, c, s, 0.0, -s, c);
}
mat3 rotY(float a) {
    float c = cos(a), s = sin(a);
    return mat3(c, 0.0, s, 0.0, 1.0, 0.0, -s, 0.0, c);
}

vec3 nmzHash33(vec3 q) {
#ifdef RECTE_LEGACY
    // GLSL 1.20 has no unsigned integers: a float hash of the same whole-number cells.
    vec3 p = fract(q * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yxz + 33.33);
    return fract((p.xxy + p.yxx) * p.zyx);
#else
    uvec3 p = uvec3(ivec3(q));
    p = p * uvec3(374761393U, 1103515245U, 668265263U) + p.zxy + p.yzx;
    p = p.yzx * (p.zxy ^ (p >> 3U));
    return vec3(p ^ (p >> 16U)) * (1.0 / vec3(0xffffffffU));
#endif
}

float hash21(vec2 p) {
#ifdef RECTE_LEGACY
    // GLSL 1.20 has no unsigned integers: a float hash of the same whole-number cells.
    vec3 q = fract(vec3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
#else
    uvec2 q = uvec2(ivec2(p)) * uvec2(1597334673U, 3812015801U);
    uint n = (q.x ^ q.y) * 1597334673U;
    return float(n) * (1.0 / 4294967295.0);
#endif
}

float vnoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + vec2(1.0, 0.0));
    float c = hash21(i + vec2(0.0, 1.0));
    float d = hash21(i + vec2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

float fbm(vec2 p) {
    float amp = 0.5;
    float sum = 0.0;
    for (int i = 0; i < 4; i++) {
        sum += amp * vnoise(p);
        p = ROT * p * 2.03;
        amp *= 0.5;
    }
    return sum;
}

vec3 starField(vec3 dir, float time) {
    vec3 c = vec3(0.0);
    vec3 p = dir * 42.0;
    float dens = 0.06;
    float amp = 1.0;
    for (int i = 0; i < 4; i++) {
        vec3 id = floor(p);
        vec3 q = fract(p) - 0.5;
        vec3 rn = nmzHash33(id);
        float core = smoothstep(0.30, 0.0, length(q));
        float hit = step(rn.x, dens);
        float tw = 0.75 + 0.25 * sin(time * (0.8 + rn.z * 1.8) + rn.y * 47.0);
        vec3 tint = mix(vec3(1.0, 0.74, 0.50), vec3(0.72, 0.86, 1.0), rn.y);
        c += hit * core * core * tint * (0.35 + 0.65 * rn.z) * tw * amp;
        p = p * 1.63 + 17.0;
        dens *= 0.62;
        amp *= 0.78;
    }
    return c;
}

vec3 meteors(vec3 rd, float time, vec3 themeTint) {
    vec3 sum = vec3(0.0);
    for (int i = 0; i < METEORS; i++) {
        float fi = float(i);
        vec3 gh = nmzHash33(vec3(fi * 13.0 + 7.0, 51.0, 3.0));

        float period = mix(2.2, 6.5, gh.x);
        float cycle = time / period + gh.y * 19.0;
        float fly = fract(cycle);
        if (fly > 0.16) {
            continue;
        }
        float t01 = fly / 0.16;

        float shower = floor(cycle);
        vec3 rnd = nmzHash33(vec3(fi * 29.0 + 5.0, shower, 11.0));
        vec3 rnd2 = nmzHash33(vec3(fi * 31.0 + 3.0, shower, 23.0));

        float az = rnd.x * TAU;
        float el = mix(0.12, 0.95, rnd.y);
        vec3 headStart = vec3(cos(el) * cos(az), sin(el), cos(el) * sin(az));

        vec3 east = normalize(cross(vec3(0.0, 1.0, 0.0), headStart));
        vec3 north = cross(headStart, east);
        vec3 dirT = normalize(-north + east * (rnd.z - 0.5) * 1.6);
        vec3 n = normalize(cross(headStart, dirT));
        vec3 ea = headStart;
        vec3 eb = cross(n, ea);

        float off = dot(rd, n);
        if (abs(off) > 0.02) {
            continue;
        }

        float along = atan(dot(rd, eb), dot(rd, ea));

        float arc = mix(0.35, 0.80, rnd2.x);
        float head = t01 * arc;
        float tailLen = mix(0.10, 0.22, rnd2.y) * (0.35 + 0.65 * t01);

        float s = along - head;
        if (s > 0.02 || s < -(tailLen + 0.05)) {
            continue;
        }

        float env = pow(sin(t01 * PI), 0.65);

        float w = mix(0.0016, 0.0026, rnd2.z);
        float line = exp(-off * off / (w * w));

        float tailT = clamp(-s / tailLen, 0.0, 1.0);
        float profile = (1.0 - tailT) * (1.0 - tailT);
        float trail = line * profile * step(s, 0.0);

        float dHead = length(vec2(s, off));
        float headCore = exp(-dHead * dHead / (0.0035 * 0.0035)) * 2.5;
        float headGlow = exp(-dHead * dHead / (0.012 * 0.012)) * 0.5;

        float sparkle = 0.85 + 0.15 * sin(along * 240.0 + shower * 12.0);

        vec3 hot = vec3(1.0, 0.97, 0.90);
        vec3 warm = mix(vec3(1.0, 0.55, 0.22), themeTint, 0.45);
        vec3 col = mix(hot, warm, tailT);

        sum += (trail * 1.35 * sparkle + headCore + headGlow) * col * env;
    }
    return sum;
}

void main() {
    float time = uTime * uSpeed;
    vec2 sp = (gl_FragCoord.xy / uResolution.xy) * 2.0 - 1.0;
    float aspect = uResolution.x / uResolution.y;

    float tanV = tan(radians(uFov) * 0.5);
    vec3 rayV = normalize(vec3(-sp.x * tanV * aspect, sp.y * tanV, 1.0));
    vec3 rd = rotY(uCameraDir.x) * rotX(uCameraDir.y) * rayV;

    vec3 tint = uColor;

    vec3 col = vec3(0.014, 0.021, 0.050) * (0.55 + 0.45 * smoothstep(-1.0, 1.0, rd.y));
    col += starField(rd, time) * 1.05;

    float band = exp(-pow((abs(rd.y) - 0.18) * 2.4, 2.0));
    float milky = fbm(rd.xz * (uScale * 0.6) + rd.y * 1.7 + time * 0.004);
    col += tint * band * pow(clamp(milky, 0.0, 1.0), 2.4) * 0.10 * (uIntensity * 100.0);

    col += meteors(rd, time, tint) * (uIntensity * 100.0);

    vec3 finalCol = clamp(col, 0.0, 16.0);
    fragColor = vec4(tanh(finalCol), uAlpha);
}
