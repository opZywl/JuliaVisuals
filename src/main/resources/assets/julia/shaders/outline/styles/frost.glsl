float needles(float a, float d, float n, float reach, float seed) {
    float at = a * n + seed;
    float id = floor(at);
    float best = 0.0;
    for (int i = -1; i <= 1; i++) {
        float k = id + float(i);
        float h = hash2(vec2(k, seed + edgeId * 3.0));
        float tall = reach * (0.25 + 0.75 * h * h);
        float lean = (hash2(vec2(k, seed + 9.0)) - 0.5) * 1.1;
        float x = (at - k - 0.5) / n - lean * d;
        float w = (0.34 / n) * (1.0 - d / tall);
        best = max(best, smoothstep(0.0, 0.35 / n * 0.5, w - abs(x)) * step(d, tall));
    }
    return best;
}

void style() {
    float reach = uOpt.x * uState.x;
    float d = max(edge, 0.0);
    float a = dot(p, run);
    float ice = 0.0;
    ice = max(ice, needles(a, d, 9.0, reach, 1.0) * 0.72);
    ice = max(ice, needles(a, d, 17.0, reach * 0.72, 5.0) * 0.88);
    ice = max(ice, needles(a, d, 31.0, reach * 0.42, 11.0));
    float rime = exp(-d * 13.0 / (0.35 + reach)) * (0.55 + 0.45 * fbm(p * 22.0));
    float skin = fbm(p * 7.0 + 3.0) * 0.30;
    vec3 c = mix(uColA, uColB, clamp(ice * 0.75 + rime * 0.5, 0.0, 1.0));
    over(uColA, inner * cover * (0.20 + skin));
    over(c, inner * clamp(ice * 0.78 + rime, 0.0, 0.94) * smoothstep(0.0, 0.10, cover + 0.05));
    vec2 g = p * 26.0;
    vec2 cell = floor(g);
    float r = hash2(cell + nor.xz * 31.0);
    float flash = step(0.93, r) * pow(pulse(uTime * (1.2 + 2.0 * fract(r * 37.0)) + r * 90.0), 10.0);
    glint(vec3(1.0), flash * inner * smoothstep(0.5, 0.1, length(fract(g) - 0.5)) * (0.25 + ice + rime));
    shine(uColA, halo(edge, uLine.y) * uLine.z);
    over(uColA * 0.55, stroke(edge, uLine.x + 1.4 * px) * 0.45);
    over(uColB, stroke(edge, uLine.x));
}
