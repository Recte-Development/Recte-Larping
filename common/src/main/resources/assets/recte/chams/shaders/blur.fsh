// One direction of a Gaussian blur, Direction.xy in pixels per tap, radius Motion.z pixels.
uniform sampler2D Source;

void main() {
    vec2 tapStep = Direction.xy * Pixel.xy;
    float radius = clamp(Motion.z, 1.0, 32.0);
    float sigma = radius * 0.5;
    vec3 rgb = vec3(0.0);
    float alphaSum = 0.0;
    float weightSum = 0.0;
    for (int i = -32; i <= 32; i++) {
        float x = float(i);
        if (abs(x) > radius) {
            continue;
        }
        float weight = exp(-x * x / (2.0 * sigma * sigma));
        vec4 tap = texture(Source, texCoord + tapStep * x);
        rgb += tap.rgb * tap.a * weight;
        alphaSum += tap.a * weight;
        weightSum += weight;
    }
    fragColor = vec4(alphaSum > 1e-5 ? rgb / alphaSum : vec3(0.0), alphaSum / weightSum);
}
