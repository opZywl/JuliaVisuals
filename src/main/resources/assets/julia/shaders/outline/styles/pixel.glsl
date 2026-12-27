void style() {
    float n = uOpt.x;
    vec2 cell = floor(p * n);
    vec2 mid = (cell + 0.5) / n;
    vec2 m = min(mid, s - mid) * n;
    float ring = floor(min(m.x, m.y));
    float wave = dot(nor, vec3(0.31, 0.57, 0.83)) + (mid.x + mid.y) * 0.9;
    vec3 place0 = vAt;
    float t = fract((floor(diag * n) / n) * 0.62 - uTime * 0.33);
    float tone = floor((abs(t - 0.5) * 2.0) * 5.0) / 4.0;
    vec3 c = mix(uColA, uColB, clamp(tone, 0.0, 1.0));
    float r = hash2(cell + wave);
    float blink = floor(pulse(uTime * (1.5 + 2.5 * fract(r * 57.0)) + r * 60.0) * 3.99) / 3.0;
    float gem0 = step(0.86, r) * blink;
    float wide = uOpt.y;
    float line = step(-0.5, ring) * step(ring, wide - 0.5);
    float check = step(0.5, fract((cell.x + cell.y) * 0.5)) * step(wide - 0.5, ring) * step(ring, wide + 0.5);
    vec2 inset = abs(fract(p * n) - 0.5);
    float bevel = step(0.40, max(inset.x, inset.y));
    over(c, cover * inner);
    shine(c, halo(edge, uLine.y) * uLine.z);
    float face = inside * mix(0.45, 1.0, front) * uState.x;
    over(mix(c, c * 0.72, bevel), (line + check * 0.60) * face);
    over(warm(c, 0.80), line * step(0.80, tone) * face * 0.75);
    over(warm(c, 0.55), gem0 * step(wide + 0.5, ring) * inner * exp(-ring * 0.34) * 0.9);
    float out0 = (1.0 - inside) * step(-1.5, ring) * step(0.60, r) * blink;
    over(c, out0 * 0.7 * uState.x);
}
