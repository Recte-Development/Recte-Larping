// Snow Ground's falling flake: a six-armed crystal with side branches that fades into a soft powder disc once it
// shrinks below a pixel. uv runs 0..1 across the flake.
vec4 snowflake(vec2 uv, vec4 color) {
    vec2 p = uv * 2.0 - 1.0;
    float r = length(p), aa = max(length(fwidth(p)), .012);
    float sector = abs(mod(atan(p.y, p.x) + .523599, 1.047198) - .523599);
    vec2 q = vec2(cos(sector), sin(sector)) * r;
    float spoke = 1.0 - smoothstep(.027, .027 + aa, q.y);
    float branch = 1.0 - smoothstep(.023, .023 + aa, abs(q.y - abs(q.x - .43) * .65));
    branch *= smoothstep(.2, .27, q.x) * (1.0 - smoothstep(.57, .64, q.x));
    float crystal = max(spoke, branch) * (1.0 - smoothstep(.74, .88, r));
    // The powder core is a disc over 82% of the flake.
    float powder = 1.0 - smoothstep(.82 - aa, .82 + aa, r);
    float detail = 1.0 - smoothstep(.035, .16, aa);
    return vec4(color.rgb, mix(powder * .8, max(crystal * .65, powder * .48), detail) * color.a);
}
