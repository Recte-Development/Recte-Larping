// Crystal View: camera-relative world vertices. The header supplies the inputs of the dialect.
VARYING vec3 vPos;
VARYING vec3 vView;
VARYING vec2 vUV;
VARYING vec4 vColor;
VARYING vec2 vAux;

void main() {
    vec4 view = MODEL_VIEW * vec4(POSITION, 1.0);
    gl_Position = ProjMat * view;
    vView = view.xyz;
    // Relative to the eye in world axes, however the model-view splits rotation and translation.
    vPos = CrystalRight.xyz * view.x + CrystalUp.xyz * view.y + CrystalBack.xyz * view.z;
    vUV = TEXCOORD;
    vColor = COLOR;
    vAux = AUX;
}
