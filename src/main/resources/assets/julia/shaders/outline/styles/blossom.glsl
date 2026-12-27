#include "outline/shapes.glsl"

void flower(vec2 q, float r, float spin, float a0) {
    q = turn(spin) * q;
    float d = petals(q, r, 5.0);
    float l = length(q);
    vec3 c = mix(warm(uColA, 0.55), uColA, smoothstep(0.1 * r, 1.0 * r, l));
    over(uColA * 0.42, cut(d - 0.010) * 0.55 * a0);
    over(c, cut(d) * a0);
    float vein = abs(sin(atan(q.y, q.x) * 2.5));
    over(uColA * 0.82, cut(d + 0.01) * smoothstep(0.20, 0.0, vein) * smoothstep(0.9 * r, 0.3 * r, l) * 0.5 * a0);
    over(uColC, cut(l - r * 0.20) * a0);
    over(warm(uColC, 0.5), cut(length(q - r * 0.05) - r * 0.08) * a0);
}

void style() {
    over(uColA, cover * inner);
    shine(uColA, halo(edge, uLine.y) * uLine.z);
    float sway = 0.022 * sin(uTime * 0.9);
    float off = (0.034 + sway * 0.4) * sin(diag * TAU * 1.5 + uTime * 0.25);
    float vine = abs(sd - off);
    float bud = uState.x;
    over(uColB * 0.45, stroke(vine, uLine.x * 1.5) * 0.45 * mine);
    float n = 5.0;
    float at = diag * n;
    float t = fract(at) - 0.5;
    float id = floor(at);
    float side = step(0.5, fract(id * 0.5)) * 2.0 - 1.0;
    vec2 q = vec2(t / n + past, across - off);
    float size = 0.062 * bud * smoothstep(0.08, 0.20, corner);
    vec2 l = turn(side * (0.85 + 0.12 * sin(uTime * 1.3 + id))) * (q - vec2(0.0, 0.0));
    l.x -= size * 0.95;
    float d = leaf(l, max(size, 0.001));
    over(uColB * 0.45, cut(d - 0.008) * 0.5 * step(0.002, size) * mine);
    over(mix(uColB, warm(uColB, 0.35), smoothstep(-0.02, 0.02, l.y)), cut(d) * step(0.002, size) * mine);
    over(uColB, stroke(vine, uLine.x) * mine);
    vec2 c0 = p - step(s * 0.5, p) * s;
    float home = dot(bits, vec3(1.0, 2.0, 4.0));
    flower(c0, uOpt.x * bud, 0.35 * sin(uTime * 0.6 + home) + home, mineAt);
    if (uOpt.y > 0.5) {
        vec2 m = vec2(dot(p, run) - len * 0.5, across - off);
        flower(m, uOpt.x * 0.62 * bud, 0.4 * sin(uTime * 0.7 + edgeId) + edgeId, mine);
    }
    for (int i = 0; i < 2; i++) {
        float f = float(i);
        float k = 2.6 + f;
        float place0 = along * k + f * 0.5;
        float cell = floor(place0) + edgeId * 11.0 + f * 57.0;
        float a = hash1(cell);
        float life = fract(uTime * (0.10 + 0.07 * a) + a * 5.0);
        vec2 w = vec2((fract(place0) - 0.5) / k + 0.05 * sin(life * 9.0 + a * 6.0) + past, across - life * uLine.y * 1.05);
        w = turn(life * 7.0 + a * 6.0) * w;
        float fall = leaf(w, 0.032);
        over(warm(uColA, 0.25), cut(fall) * smoothstep(0.0, 0.15, life) * smoothstep(1.0, 0.6, life) * step(0.35, a) * grown * mine);
    }
}
