void style() {
    float n = uOpt.x;
    float gap = 4.0 / n;
    float behind = fract((uTime * 0.85 - lap()) / gap) * gap;
    float tail = exp(-behind * 3.2 / uOpt.y);
    float ahead = (gap - behind) * len;
    float head = max(exp(-behind * behind * len * len * 260.0), exp(-ahead * ahead * 260.0));
    float b = max(tail, head);
    vec3 c = mix(uColB, uColA, smoothstep(0.05, 0.75, b));
    over(uColB, cover * inner);
    shine(c, halo(edge, uLine.y * (0.35 + 0.65 * b)) * uLine.z * (b * 1.15 + 0.10));
    over(uColB, stroke(edge, uLine.x * 0.55) * uOpt.z);
    over(c, stroke(edge, uLine.x * (0.45 + 0.75 * b)) * smoothstep(0.02, 0.30, b));
    over(warm(c, 0.88), stroke(edge, uLine.x * 0.62 * b) * smoothstep(0.35, 0.9, b));
    shine(warm(uColA, 0.5), head * halo(edge, uLine.y * 0.8) * uLine.z);
}
