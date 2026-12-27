void style() {
    vec2 c0 = p - step(s * 0.5, p) * s;
    float home = hash1(dot(bits, vec3(3.0, 7.0, 13.0)));
    over(uColB * 0.35, cover * inner);
    vec2 g = p * uOpt.x;
    vec2 cell = floor(g);
    float r = hash2(cell + nor.xy * 17.0 + nor.z * 5.0);
    vec2 q = (fract(g) - 0.5 - (vec2(hash2(cell + 3.1), hash2(cell + 9.7)) - 0.5) * 0.6) / uOpt.x;
    float tiny = sparkle(q, 0.045 + 0.05 * r) * step(0.45, r) * pulse(uTime * (1.0 + 2.0 * r) + r * 40.0);
    glint(uColA, tiny * inner * smoothstep(0.0, 0.10, cover));
    float lit = 0.35 + 0.65 * smoothstep(0.2, 0.9, pulse(uTime * 0.8 + hash1(edgeId) * TAU));
    float line = stroke(edge, uLine.x) * smoothstep(0.03, 0.11, corner) * lit;
    shine(uColB, halo(edge, uLine.y) * uLine.z * lit * 0.8);
    over(uColB, line);
    over(warm(uColA, 0.6), stroke(edge, uLine.x * 0.4) * smoothstep(0.03, 0.11, corner) * lit);
    float mid = len * (0.32 + 0.36 * hash1(edgeId + 40.0));
    vec2 m = vec2(dot(p, run) - mid, across);
    float small = sparkle(m, uOpt.y * 0.62) * (0.65 + 0.35 * sin(uTime * 2.4 + edgeId));
    float big = sparkle(c0, uOpt.y * (0.86 + 0.14 * sin(uTime * 1.7 + home * TAU)));
    float light = (big * 1.35 * mineAt + small * mine) * uState.x;
    over(uColB * 0.6, smoothstep(0.12, 0.6, light) * 0.5);
    glint(mix(uColA, vec3(1.0), 0.35), light);
    ink.a = max(ink.a, min(light, 1.0) * 0.7);
}
