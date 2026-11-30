// The material tags chunk vertices carry in their color's alpha byte (see VertexTags) and the motion they ask
// for, shared by the terrain vertex shaders of every version. Import after the RecteMaterial values.

float windEnvelope(vec2 p, float t) {
    float front = .5 + .5 * sin(dot(p, vec2(.021, .013)) - t * .55);
    float swell = .5 + .5 * sin(t * .23 + p.x * .004);
    return mix(1.0, .35 + 1.25 * front * (.6 + .4 * swell), WindTime.z);
}

vec3 foliageMotion(vec3 p, float flutter) {
    float t = WindTime.x;
    float phase = dot(p, vec3(.37, .19, .61));
    float envelope = windEnvelope(p.xz, t);
    float swing = .55 * sin(t * 1.35 + phase) + .45 * sin(t * .77 + phase * .6);
    vec3 offset = vec3(swing * .9 + sin(t * 3.9 + phase * 2.3) * (.12 + .18 * flutter),
                       sin(t * 2.7 + phase * 1.4) * .12 * flutter,
                       swing * .6 + cos(t * 3.3 + phase * 1.9) * (.12 + .18 * flutter));
    offset.xz += vec2(.35, .22) * (envelope - .6);
    return offset * envelope;
}

float waterHeight(vec2 p, float t) {
    return .5 * sin(dot(p, vec2(.38, .21)) + t * 1.1)
        + .3 * sin(dot(p, vec2(-.27, .46)) + t * 1.4)
        + .14 * sin(dot(p, vec2(.71, -.53)) + t * 2.1)
        + .06 * sin(dot(p, vec2(-.93, -.88)) + t * 2.9);
}

bool isTagged(int code) {
    return code >= 2 && code <= 254;
}

// 0 not water, 1 still, 2 flowing, 3 falling, 4 droplet water the Volumetric option hides.
int waterKindOf(int code) {
    return code == 224 ? 1 : code >= 192 && code < 224 ? 2 : code == 160 ? 3 : code == 150 ? 4 : 0;
}

vec2 waterFlowOf(int code) {
    if (code < 192 || code >= 224) return vec2(0);
    float direction = float(code - 192) * .19634954;
    return vec2(cos(direction), sin(direction));
}

// How far a water surface vertex rises; heightInBlock is the fractional part of its height, 0 at the bottom of
// a block, where the sides of a water column meet the bed and stay put.
float waterWave(int kind, float heightInBlock, vec2 cameraRelativeXZ) {
    if (kind < 1 || kind > 2 || heightInBlock <= .02) return 0.0;
    return (waterHeight(cameraRelativeXZ + Camera.xz, WindTime.w) - .5) * .07 * Water.y * Water.x * (1.0 + Sky.a * .6);
}

// The sway of leaves, vines and plants and the bend of natural trees, from the undisplaced world position.
vec3 foliageOffset(int code, vec3 world) {
    float weight = code == 254 ? .075 : code == 253 ? .05 : code >= 150 && code <= 240 ? float(code - 150) * .0026 : 0.0;
    float leaf = code == 254 || code == 253 || code >= 2 && code <= 99 ? 1.0 : 0.0;
    float treeHeight = code >= 100 && code <= 149 ? float(code - 100) * .5 : code >= 2 && code <= 99 ? float(code - 2) * .25 : -1.0;
    if (treeHeight >= 0.0 && leaf > .5) weight = .075;
    vec3 offset = vec3(0);
    if (weight > 0.0) offset += foliageMotion(world, leaf) * weight * WindTime.y;
    if (treeHeight >= 0.0) {
        float phase = dot(world.xz, vec2(.045, .031));
        float envelope = windEnvelope(world.xz, WindTime.x);
        float swing = .6 * sin(WindTime.x * .85 + phase) + .4 * sin(WindTime.x * .53 + phase * 1.7);
        vec2 bend = vec2(.9, .6) * swing * .6 + vec2(.35, .22) * (envelope - .4);
        float amount = pow(treeHeight, 1.5) * .0045 * envelope * WindTime.y;
        offset += vec3(bend.x * amount, -abs(amount) * .08, bend.y * amount);
    }
    return offset;
}

float snowCapOf(int code) {
    return code == 252 || code == 249 ? 1.0 : 0.0;
}

// Snow settles on tagged snow faces and on leaves and tree trunks.
float snowEligibleOf(int code) {
    return code == 249 || code == 251 || code == 252 || code == 254 || code >= 2 && code <= 149 ? 1.0 : 0.0;
}
