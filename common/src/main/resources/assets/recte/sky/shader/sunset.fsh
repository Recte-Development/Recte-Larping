// Adapted from a CC0 shader; original field math retained.
#define Direction skyDirection
#define vColor vec4(1.0)
#define Time (SkyTimeResolution.x * SkyMotion.x)
#define Accent SkyColorAlpha.rgb
#define ColorModulator vec4(1.0, 1.0, 1.0, SkyColorAlpha.a)

// Integer lattice hash for star cells, exact on whole-number cells however far coordinates travel.
// GLSL 1.20 has no unsigned integers and hashes the same cells in floats.
#ifndef RECTE_LEGACY
const uvec3 LATTICE = uvec3(0x8da6b343u, 0xd8163841u, 0xcb1ab31fu);
#endif
float hash13(vec3 p) {
#ifdef RECTE_LEGACY
    vec3 q = fract(floor(p + 0.5) * 0.1031);
    q += dot(q, q.zyx + 31.32);
    return fract((q.x + q.y) * q.z);
#else
    uvec3 c = uvec3(ivec3(floor(p + 0.5))) * LATTICE;
    uint h = c.x + c.y + c.z;
    h ^= h >> 16u; h *= 0x7feb352du; h ^= h >> 15u; h *= 0x846ca68bu; h ^= h >> 16u;
    return float(h >> 8u) * (1.0 / 16777216.0);
#endif
}

// Value noise lattice from noise.png. G holds R shifted by
// (37, 17) texels, the step between neighboring z slices, so one bilinear fetch with smoothstep
// weights returns both slices. Cells wrap to the 256-texel period before use, so coordinates stay
// exact however far the drifting noise travels. Eight integer hashes per call cost weak GPUs most
// of their frame time.
uniform sampler2D SkyNoise;
float vnoise(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    vec2 cell = mod(i.xy + vec2(37.0, 17.0) * mod(i.z, 256.0), 256.0);
    vec2 slices = textureLod(SkyNoise, (cell + f.xy + 0.5) / 256.0, 0.0).rg;
    return mix(slices.x, slices.y, f.z);
}

float fbm(vec3 p, int oct) {
    float v = 0.0;
    float a = 0.5;
    for (int i = 0; i < 6; i++) {
        if (i >= oct) break;
        v += a * vnoise(p);
        p = p * 2.07 + vec3(1.7, 9.2, 4.3);
        a *= 0.5;
    }
    return v;
}

// Detailed clouds on a horizontal plane at the given altitude.
// The ray meets the plane at d * (altitude / d.y).
float cloudShape(vec3 d, float altitude, vec2 wind, float scale, float low, float high, int oct) {
    // A smooth fade toward the horizon instead of a hard cut, which used to leave
    // a visible horizontal seam at d.y == 0.012.
    if (d.y < 0.001) return 0.0;
    vec3 p = d * (altitude / max(d.y, 0.001));
    p.xz += wind;
    float n = fbm(vec3(p.x * scale, p.z * scale, altitude * 0.5), oct);
    float result = smoothstep(low, high, n);
    // Smooth fade-out at the horizon: clouds vanish gradually for d.y in [0.001, 0.08].
    result *= smoothstep(0.001, 0.08, d.y);
    return result;
}

void main() {
    vec3 d = normalize(Direction);
    float t = Time;

    // The sun low on the horizon with a slight sway, a frozen moment of sunset.
    vec3 sunDir = normalize(vec3(0.55 + sin(t * 0.04) * 0.04, 0.07, 0.80 + cos(t * 0.04) * 0.04));
    float toSun = max(0.0, dot(d, sunDir));

    vec3 accent = max(Accent, vec3(0.05));

    // Sky palette.
    vec3 skyZenith   = vec3(0.045, 0.025, 0.165);  // deep violet at the zenith
    vec3 skyHigh     = vec3(0.420, 0.180, 0.420);  // magenta
    vec3 skyMid      = vec3(0.950, 0.400, 0.350);  // pink coral
    vec3 skyLow      = vec3(1.000, 0.620, 0.250);  // orange
    vec3 skyEmber    = vec3(0.450, 0.050, 0.100);  // smoldering embers below the horizon

    vec3 sky;
    if (d.y > 0.55) {
        sky = mix(skyHigh, skyZenith, smoothstep(0.55, 1.0, d.y));
    } else if (d.y > 0.18) {
        sky = mix(skyMid, skyHigh, smoothstep(0.18, 0.55, d.y));
    } else if (d.y > 0.0) {
        sky = mix(skyLow, skyMid, smoothstep(0.0, 0.18, d.y));
    } else {
        sky = mix(skyEmber, skyLow, smoothstep(-0.45, 0.0, d.y));
    }

    // A light accent tint, so the color setting shows.
    sky = mix(sky, sky * mix(vec3(1.0), accent * 1.6, 0.55), 0.30);

    // Warm halo around the sun.
    sky += vec3(1.00, 0.65, 0.25) * pow(toSun, 8.0) * 0.55;
    sky += vec3(1.00, 0.85, 0.40) * pow(toSun, 24.0) * 0.85;

    // Soft shimmer of the air.
    float shimmer = fbm(vec3(d.xz * 4.0, t * 0.6), 3) * 0.04;
    sky += vec3(1.0, 0.9, 0.7) * shimmer * (1.0 - smoothstep(0.0, 0.4, abs(d.y)));

    // Clouds: three layers at different heights.
    vec2 wind = vec2(t * 0.55, t * 0.32);
    float c1 = cloudShape(d, 1.20, wind,        0.55, 0.42, 0.78, 5);  // far, cirrus
    float c2 = cloudShape(d, 0.55, wind * 0.85, 1.10, 0.45, 0.82, 5);  // middle
    float c3 = cloudShape(d, 0.30, wind * 0.65, 2.00, 0.50, 0.85, 4);  // near, cumulus

    // Layered composite: each layer covers the next.
    float cloudCover = c1;
    cloudCover = cloudCover + c2 * (1.0 - cloudCover);
    cloudCover = cloudCover + c3 * (1.0 - cloudCover);

    // Density that dims the sky behind the clouds.
    float cloudDepth = clamp(c1 + c2 * 0.85 + c3 * 0.65, 0.0, 1.0);

    // Sunlight on the clouds: lit sides turn golden, shaded sides dark lilac.
    float sunFacing = pow(clamp(dot(normalize(d * 0.85 + sunDir * 0.15), sunDir), 0.0, 1.0), 2.5);
    float backlight = pow(toSun, 4.5);
    vec3 cloudShadow = mix(vec3(0.18, 0.10, 0.22), vec3(0.45, 0.25, 0.35), 0.5 + 0.5 * d.y);
    vec3 cloudLit    = mix(vec3(1.00, 0.78, 0.45), vec3(1.00, 0.55, 0.30), 0.4);
    vec3 cloudFire   = vec3(1.00, 0.92, 0.65);  // fiery backlight at the edges
    vec3 cloudColor  = mix(cloudShadow, cloudLit, sunFacing);
    cloudColor = mix(cloudColor, cloudFire, backlight * 0.55);

    // Silver lining on cloud edges when the sun is behind them.
    float edgeMask = clamp(c2 - c3, 0.0, 1.0);
    edgeMask *= smoothstep(0.0, 0.4, c2) * (1.0 - smoothstep(0.6, 0.95, c2));
    cloudColor += cloudFire * edgeMask * backlight * 0.9;

    // Clouds over the sky.
    vec3 color = mix(sky, cloudColor, cloudDepth);

    // Sun disc and corona.
    float sunAng = acos(clamp(toSun, -1.0, 1.0));
    float sunDisc = smoothstep(0.028, 0.022, sunAng);
    float sunCorona = exp(-sunAng * 25.0) * 0.40;
    float sunWideHalo = exp(-sunAng * 4.0) * 0.18;
    color += vec3(1.00, 0.95, 0.72) * sunDisc * 4.5 * (1.0 - cloudDepth * 0.85);
    color += vec3(1.00, 0.65, 0.30) * sunCorona;
    color += vec3(1.00, 0.55, 0.25) * sunWideHalo * (1.0 - cloudDepth * 0.5);

    // God rays through the clouds.
    {
        float rays = 0.0;
        for (int i = 1; i < 10; i++) {
            float u = float(i) / 10.0;
            vec3 s = normalize(mix(d, sunDir, u));
            float dens = cloudShape(s, 0.85, wind * 0.9, 0.95, 0.40, 0.80, 3);
            rays += (1.0 - dens) * (1.0 - u);
        }
        rays /= 10.0;
        float rayMask = pow(toSun, 5.0);
        color += vec3(1.00, 0.72, 0.38) * rays * rayMask * 0.85;
    }

    // Lens flare: a few bright glints on the line from the view toward the sun, simplified.
    {
        // Project d onto the plane perpendicular to sunDir.
        vec3 sunPerp = d - sunDir * dot(d, sunDir);
        float perpLen = length(sunPerp);
        if (perpLen > 0.001) {
            // Glints appear at three positions along the line away from the sun.
            for (int i = 0; i < 3; i++) {
                float fp = -0.15 + float(i) * 0.18;
                vec3 flarePos = normalize(sunDir + sunPerp / max(perpLen, 0.0001) * fp * 0.3);
                float fd = max(0.0, 1.0 - dot(d, flarePos));
                float flare = exp(-fd * 600.0) * (0.4 - float(i) * 0.10);
                vec3 flareCol = (i == 0) ? vec3(1.0, 0.7, 0.4)
                              : (i == 1) ? vec3(0.6, 0.9, 1.0)
                                         : vec3(1.0, 0.5, 0.7);
                color += flareCol * flare * (1.0 - cloudDepth * 0.7) * pow(toSun, 2.0);
            }
        }
    }

    // Faint stars in the upper half of the sky.
    if (d.y > 0.5) {
        float starFade = smoothstep(0.50, 0.90, d.y) * (1.0 - cloudDepth * 0.85);
        vec3 sp = d * 200.0;
        vec3 si = floor(sp);
        float sh = hash13(si);
        if (sh > 0.991) {
            vec3 sf = fract(sp) - 0.5;
            float disc = 1.0 - smoothstep(0.0, 0.05, length(sf));
            float twinkle = max(0.0, 0.4 + 0.6 * sin(t * 2.8 + sh * 67.0));
            color += vec3(1.0, 0.95, 0.85) * disc * twinkle * 0.65 * starFade;
        }
    }

    // Soft haze over the horizon, without a hard silhouette.
    {
        float hazeBand = exp(-d.y * d.y * 80.0);
        float hazeNoise = fbm(vec3(d.xz * 5.0 + wind * 0.05, 0.0), 3);
        vec3 hazeCol = mix(skyEmber, skyLow, 0.6);
        color = mix(color, color * 0.85 + hazeCol * 0.25, hazeBand * (0.40 + 0.30 * hazeNoise));
    }

    // Tone mapping: strong Reinhard plus a slight gamma for a cinematic look.
    color = color / (1.0 + color * 0.45);
    // Negative star brightness in the legacy shader made fractional gamma undefined.
    color = pow(max(color, vec3(0.0)), vec3(0.92));

    fragColor = vec4(color, 1.0) * ColorModulator;
}
