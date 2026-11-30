mat3 skyRotateX(float angle) {
    float c = cos(angle), s = sin(angle);
    return mat3(1.0, 0.0, 0.0, 0.0, c, s, 0.0, -s, c);
}
mat3 skyRotateY(float angle) {
    float c = cos(angle), s = sin(angle);
    return mat3(c, 0.0, s, 0.0, 1.0, 0.0, -s, 0.0, c);
}
void main() {
    // A single oversized triangle covers every pixel once. Native world projection cannot clip it.
    gl_Position = vec4(Position.xy, 0.0, 1.0);
    float tanV = tan(radians(SkyCamera.z) * 0.5);
    float aspect = SkyTimeResolution.y / max(1.0, SkyTimeResolution.z);
    vec3 ray = vec3(-Position.x * tanV * aspect, Position.y * tanV, 1.0);
    // Native camera screen-right points toward -X at yaw zero, while forward points toward +Z.
    // Core and post effects use the same unnormalized world ray; fragment stages normalize it.
    skyDirection = skyRotateY(SkyCamera.x) * skyRotateX(SkyCamera.y) * ray;
}
