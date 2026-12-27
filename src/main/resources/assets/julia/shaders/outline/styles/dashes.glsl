void style() {
    float t = fract(diag * uOpt.x - uTime * 0.9) - 0.5;
    float d = length(vec2(max(abs(t) - 0.5 * uOpt.y, 0.0) / uOpt.x, edge));
    vec3 c = mix(uColA, uColB, pulse(diag * 1.7 - uTime * 0.7));
    over(c, cover * inner);
    shine(c, halo(d, uLine.y) * uLine.z);
    over(c * 0.22, stroke(d, uLine.x + 1.6 * px) * 0.45 * mine);
    over(c, stroke(d, uLine.x) * mine);
    over(warm(c, 0.75), stroke(d, uLine.x * 0.45) * 0.85 * mine);
}
