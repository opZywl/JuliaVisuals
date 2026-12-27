float segment(vec2 q, vec2 a, vec2 b) {
    vec2 e = b - a;
    vec2 w = q - a;
    return length(w - e * clamp(dot(w, e) / dot(e, e), 0.0, 1.0));
}

void style() {
    float past = uOpt.x * uState.x;
    over(uColB, cover * inner);
    vec2 g = abs(fract(p * 8.0 + 0.5) - 0.5) / 8.0;
    vec2 g2 = abs(fract(p * 2.0 + 0.5) - 0.5) / 2.0;
    float fine = clamp(1.0 - min(g.x, g.y) / px, 0.0, 1.0) * 0.16 + clamp(1.0 - min(g2.x, g2.y) / px, 0.0, 1.0) * 0.20;
    over(uColA, fine * inner * smoothstep(0.0, 0.12, cover));
    float d = segment(p, vec2(-past, 0.0), vec2(s.x + past, 0.0));
    d = min(d, segment(p, vec2(-past, s.y), vec2(s.x + past, s.y)));
    d = min(d, segment(p, vec2(0.0, -past), vec2(0.0, s.y + past)));
    d = min(d, segment(p, vec2(s.x, -past), vec2(s.x, s.y + past)));
    shine(uColB, halo(d, uLine.y) * uLine.z);
    float a = dot(p, run);
    float t = abs(fract(a * 4.0 + 0.5) - 0.5) / 4.0;
    float main0 = step(0.47, abs(fract(a) - 0.5) + 0.0) + step(abs(fract(a) - 0.5), 0.03);
    float tick = max(t, max(edge - mix(0.028, 0.055, clamp(main0, 0.0, 1.0)), 0.0)) + (1.0 - step(-0.01, corner)) * 9.0;
    over(uColA, stroke(tick, uLine.x * 0.6) * inside * front * 0.9);
    vec2 c0 = p - s * 0.5;
    float march = step(0.42, fract((c0.x + c0.y) * 7.0 - uTime * 0.35));
    float cross0 = min(abs(c0.x - c0.y), abs(c0.x + c0.y)) * 0.7071;
    float march2 = step(0.42, fract(length(c0) * 9.0 - uTime * 0.5));
    over(uColA, stroke(cross0, uLine.x * 0.45) * march2 * inner * uOpt.y * 0.55);
    float ring = abs(length(c0) - 0.085);
    float plus = max(min(abs(c0.x), abs(c0.y)), max(abs(c0.x), abs(c0.y)) - 0.05);
    over(uColA, stroke(min(ring, plus), uLine.x * 0.5) * inner * uOpt.y * 0.9);
    over(uColA, stroke(d, uLine.x) * mix(0.55, 1.0, front));
}
