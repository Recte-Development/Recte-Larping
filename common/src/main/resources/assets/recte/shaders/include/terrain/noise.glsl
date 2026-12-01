// Hash and value noise shared by the snow, wet ground and water materials.
float randomCell(vec2 cell) {
    return fract(sin(dot(cell, vec2(127.1, 311.7))) * 43758.5453);
}

float noiseField(vec2 p) {
    vec2 cell = floor(p), q = fract(p);
    q = q * q * (3.0 - 2.0 * q);
    return mix(mix(randomCell(cell), randomCell(cell + vec2(1, 0)), q.x),
               mix(randomCell(cell + vec2(0, 1)), randomCell(cell + vec2(1, 1)), q.x), q.y);
}
