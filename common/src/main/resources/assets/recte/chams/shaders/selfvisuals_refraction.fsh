// Liquid Glass: the scene behind the player, shifted along the glass's screen-space normal. Mask holds the normal in
// red and green and the strength in alpha; GlassDepth is the scene depth with the glass drawn into it.
// Displacement: the shift at full strength, in texture coordinates.
uniform sampler2D Source;
uniform sampler2D Mask;
uniform sampler2D SceneDepth;
uniform sampler2D GlassDepth;

void main() {
    vec4 mask = texture(Mask, texCoord);
    if (mask.a < 0.001) {
        discard;
    }
    vec2 shifted = clamp(texCoord + (mask.rg * 2.0 - 1.0) * Displacement.xy * mask.a, 0.0, 1.0);
    float glass = texture(GlassDepth, texCoord).r;
    // Anything in front of the glass stays where it is rather than being pulled into it.
    if (texture(SceneDepth, shifted).r < glass - max(0.00001, (1.0 - glass) * 0.012)) {
        shifted = texCoord;
    }
    vec4 scene = texture(Source, texCoord);
    fragColor = vec4(mix(scene.rgb, texture(Source, shifted).rgb, mask.a), scene.a);
}
