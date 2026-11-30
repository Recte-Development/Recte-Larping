// SelfVisuals material: the player's own model and texture. The header supplies the dialect's inputs and the
// material values (MATERIAL_*), which are vertex attributes in the core dialect and uniforms in the legacy one.
VARYING vec2 texCoord0;
VARYING vec4 vertexColor;
VARYING float hue;
VARYING float surfaceLight;
VARYING vec3 viewPosition;
VARYING vec3 viewNormal;
VARYING vec3 secondaryColor;
VARYING float shading;
VARYING float patternScale;
VARYING vec3 environmentColor;
VARYING vec2 faceCoord;

void main() {
    vec4 view = MODEL_VIEW * vec4(POSITION, 1.0);
    gl_Position = ProjMat * view;
    viewPosition = view.xyz;
    viewNormal = normalize(VIEW_NORMAL);
    // Two fixed lights in world axes, so the shading stays put as the camera turns.
    vec3 n = normalize(WORLD_NORMAL);
    surfaceLight = 0.58 + 0.3 * max(dot(n, normalize(vec3(-0.3, 0.85, 0.45))), 0.0)
            + 0.12 * max(dot(n, normalize(vec3(0.8, 0.2, -0.6))), 0.0);
    texCoord0 = TEXCOORD;
    vertexColor = MATERIAL_COLOR;
    hue = MATERIAL_HUE;
    secondaryColor = MATERIAL_SECONDARY;
    shading = MATERIAL_SHADING;
    patternScale = MATERIAL_PATTERN_SCALE;
    environmentColor = MATERIAL_ENVIRONMENT;
    faceCoord = MATERIAL_FACE;
}
