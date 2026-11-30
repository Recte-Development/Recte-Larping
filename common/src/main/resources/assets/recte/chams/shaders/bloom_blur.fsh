// One axis of a nine-tap Gaussian blur, read as five linear taps. BlurStep is one texel of the target.
uniform sampler2D Source;

void main() {
    vec2 axis = BlurStep.xy;
    vec4 sum = texture(Source, texCoord) * 0.227027;
    sum += (texture(Source, texCoord + axis * 1.384615) + texture(Source, texCoord - axis * 1.384615)) * 0.316216;
    sum += (texture(Source, texCoord + axis * 3.230769) + texture(Source, texCoord - axis * 3.230769)) * 0.070270;
    fragColor = sum;
}
