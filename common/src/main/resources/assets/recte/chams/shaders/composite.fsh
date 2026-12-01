// Hand Chams: the outline and fill over their blurred halo, blended over the frame. Motion.w: glow intensity.
uniform sampler2D Source;
uniform sampler2D Glow;

void main() {
    vec4 edge = texture(Source, texCoord);
    vec4 glow = texture(Glow, texCoord);
    float halo = pow(clamp(glow.a, 0.0, 1.0), 0.6) * Motion.w;
    float alpha = edge.a + halo * (1.0 - edge.a);
    vec3 color = alpha > 0.001 ? (edge.rgb * edge.a + glow.rgb * halo * (1.0 - edge.a)) / alpha : vec3(0.0);
    fragColor = vec4(color, alpha > 0.001 ? alpha : 0.0);
}
