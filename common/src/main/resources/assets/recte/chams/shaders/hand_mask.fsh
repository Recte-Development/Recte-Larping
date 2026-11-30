// Hand Chams: the hand silhouette, from the frame before and after the hand pass.
uniform sampler2D Before;
uniform sampler2D After;
uniform sampler2D HandDepth;

void main() {
    // Depth is cleared to 1 right before the hand pass, so anything nearer is the hand.
    float opaque = texture(HandDepth, texCoord).r < 1.0 ? 1.0 : 0.0;
    // Translucent item geometry can change color without writing depth.
    vec3 difference = abs(texture(After, texCoord).rgb - texture(Before, texCoord).rgb);
    float translucent = smoothstep(1.0 / 255.0, 3.0 / 255.0, max(difference.r, max(difference.g, difference.b)));
    fragColor = vec4(1.0, 1.0, 1.0, max(opaque, translucent));
}
