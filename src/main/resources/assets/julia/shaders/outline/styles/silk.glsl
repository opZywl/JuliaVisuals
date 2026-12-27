void style() {
    float count = uOpt.x;
    float free = 0.30 + 0.70 * smoothstep(0.0, 0.18, corner);
    over(mix(uColA, uColB, 0.5), cover * inner);
    for (int i = 0; i < 5; i++) {
        float f = float(i);
        if (f >= count) break;
        float t = f / max(count - 1.0, 1.0);
        float phase = uTime * (0.75 + 0.21 * f) + f * 2.4;
        float off = uOpt.y * free * (0.66 * sin(diag * TAU - phase) + 0.34 * sin(diag * TAU * 2.0 + phase * 1.31 + f));
        float thin = 0.62 + 0.38 * sin(diag * TAU * 0.5 + phase * 0.9);
        float d = abs(sd - off);
        vec3 c = mix(uColA, uColB, t);
        shine(c, halo(d, uLine.y) * uLine.z * 0.62 * mix(0.4, 1.0, mine));
        over(c * 0.42, stroke(d, uLine.x * thin * 1.4 + px) * 0.42 * mine);
        over(warm(c, 0.14), stroke(d, uLine.x * thin) * 0.94 * mine);
        over(warm(c, 0.85), stroke(d, uLine.x * thin * 0.32) * 0.7 * mine);
    }
}
