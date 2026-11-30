// SelfVisuals bloom: the blurred glow, added onto the frame. BloomStrength.x scales it.
uniform sampler2D Source;

void main() {
    fragColor = vec4(texture(Source, texCoord).rgb * BloomStrength.x, 0.0);
}
