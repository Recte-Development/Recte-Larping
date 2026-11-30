void main() {
    skyDirection = Position;
    // Project a direction (w = 0): view bobbing multiplies a translation into ProjMat, which would shift
    // this unit cube by degrees. Bob and hurt rotations still apply. Pin to the far plane (depth cleared to 1).
    vec4 clip = ProjMat * vec4(mat3(ModelViewMat) * Position, 0.0);
    gl_Position = vec4(clip.xy, clip.w, clip.w);
}
