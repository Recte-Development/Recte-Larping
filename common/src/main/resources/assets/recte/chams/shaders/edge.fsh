// Hand Chams: the gradient fill inside the silhouette and the outline band around it.
// Shape: line width px, gradient scale, fill opacity, outline opacity. Motion.y: gradient phase.
uniform sampler2D Source;

const float TAU = 6.28318530718;

void main() {
    vec4 center = texture(Source, texCoord);
    float neighbor = 0.0;
    for (int i = 0; i < 8; i++) {
        float angle = TAU * float(i) / 8.0;
        vec2 offset = vec2(cos(angle), sin(angle)) * Pixel.xy * max(Shape.x, 1.0);
        neighbor = max(neighbor, max(texture(Source, texCoord + offset).a, texture(Source, texCoord + offset * 0.5).a));
    }
    float alpha = max((1.0 - center.a) * neighbor * Shape.w, center.a * Shape.z);
    float phase = (texCoord.x + (1.0 - texCoord.y)) * 0.5 * Shape.y - Motion.y;
    vec4 color = mix(Color1, Color2, 0.5 + 0.5 * sin(TAU * phase));
    fragColor = alpha > 0.001 ? vec4(color.rgb, alpha * color.a) : vec4(0.0);
}
