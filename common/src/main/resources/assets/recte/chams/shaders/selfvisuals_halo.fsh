// SelfVisuals outline: a border just outside the player's silhouette and, with Outline Bloom, a soft halo past it.
// HaloColor: outline color and opacity. HaloShape: thickness in pixels, halo strength (0 without the halo), and one
// pixel in texture coordinates. Source is the blurred silhouette when there is a halo.
uniform sampler2D Source;
uniform sampler2D Mask;

const float TAU = 6.28318530718;

void main() {
    float inside = texture(Mask, texCoord).a;
    bool halo = HaloShape.y > 0.0;
    float around = inside;
    float glow = halo ? texture(Source, texCoord).a : 0.0;
    for (int i = 0; i < 16; i++) {
        float angle = TAU * float(i) / 16.0;
        vec2 offset = vec2(cos(angle), sin(angle)) * HaloShape.zw * HaloShape.x;
        around = max(around, texture(Mask, texCoord + offset).a);
        if (halo) {
            glow += texture(Source, texCoord + offset * 0.65).a * 0.0625;
        }
    }
    float border = max(0.0, around - inside) * HaloColor.a;
    float soft = max(0.0, glow * 0.5 - inside) * HaloShape.y;
    fragColor = vec4(HaloColor.rgb, clamp(border + soft, 0.0, 1.0));
}
