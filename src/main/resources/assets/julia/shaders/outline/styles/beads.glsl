#include "outline/shapes.glsl"

float bead(vec2 q, float r) {
    if (uOpt.x < 0.5) return heart(q, r);
    if (uOpt.x < 1.5) return star(q, r * 1.12);
    if (uOpt.x < 2.5) return petals(q, r, 5.0);
    if (uOpt.x < 3.5) return gem(q, r);
    if (uOpt.x < 4.5) return paw(q, r);
    return length(q) - r * 0.62;
}

void style() {
    float n = uOpt.y;
    float at = diag * n - uTime * 0.55;
    float t = fract(at) - 0.5;
    float id = floor(at);
    vec2 q = upright(run * (t / n) + p - foot);
    float beat = 0.88 + 0.12 * sin(uTime * 3.2 + id * 1.3);
    float r = uOpt.z * beat * smoothstep(0.0, 0.5 / n, corner + 0.16 / n) * uState.x;
    float d = bead(q, r);
    vec3 c = mix(uColA, uColB, step(0.5, fract(id * 0.5)));
    over(c, cover * inner);
    shine(c, halo(d, uLine.y) * uLine.z * mix(0.35, 1.0, mine));
    over(uColA, stroke(edge, uLine.x) * 0.55 * smoothstep(0.0, 0.02, d));
    over(c * 0.24, cut(d - 0.011) * 0.5 * mine);
    over(c, cut(d) * mine);
    vec2 lit = q - vec2(-0.26, 0.30) * r;
    over(vec3(1.0), smoothstep(0.34 * r, 0.10 * r, length(lit)) * cut(d + 0.006) * 0.75 * mine);
}
