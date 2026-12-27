float around() {
    vec3 n = nor;
    if (n.z < -0.5) return p.x;
    if (n.x > 0.5) return uSize.x + p.x;
    if (n.z > 0.5) return uSize.x * 2.0 + uSize.z - p.x;
    return (uSize.x + uSize.z) * 2.0 - p.x;
}

void style() {
    vec3 c = mix(uColA, uColB, pulse(diag * 1.2 - uTime * 0.6));
    float top = step(0.5, axis < 0.5 || axis > 1.5 ? bits.y : 0.0);
    over(c, cover * inner);
    if (abs(nor.y) < 0.5) {
        float h = vAt.y - uSize.y;
        float a = around();
        float tall = uOpt.x * (0.45 + 0.75 * noise(vec2(a * 2.6 + uTime * 0.32, uTime * 0.23)));
        float rays = 0.40 + 0.60 * noise(vec2(a * 9.0 - uTime * 0.7, uTime * 0.5)) + 0.35 * noise(vec2(a * 27.0 + uTime * 0.9, 3.0));
        float sides = smoothstep(-0.05, 0.02, min(p.x, s.x - p.x));
        float veil = h > 0.0 ? exp(-h * 2.6 / tall) * smoothstep(uOpt.x * 1.25, uOpt.x * 0.7, h) : exp(h * 9.0) * 0.7;
        vec3 sky = mix(uColA, uColB, clamp(h / (tall * 0.9), 0.0, 1.0));
        shine(sky, veil * rays * sides * uLine.z * uState.x * 0.72);
    }
    shine(c, halo(edge, uLine.y) * uLine.z * (0.25 + 0.55 * top));
    over(c, stroke(edge, uLine.x * (0.65 + 0.35 * top)) * (0.45 + 0.55 * top));
    over(warm(c, 0.8), stroke(edge, uLine.x * 0.42) * top);
}
