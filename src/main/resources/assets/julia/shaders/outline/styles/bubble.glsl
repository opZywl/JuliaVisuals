void style() {
    vec3 look = normalize(uEye - vAt);
    float facing = abs(dot(look, nor));
    float r = uOpt.y * min(s.x, s.y) * 0.5;
    vec2 q = abs(p - s * 0.5) - s * 0.5 + r;
    float d = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
    float body = cut(d) * front * uState.x;
    vec2 w = p * 1.7 + nor.xy * 3.0;
    float swirl = fbm(w + vec2(fbm(w + uTime * 0.13), fbm(w - uTime * 0.11 + 5.0)) * 1.4);
    float bend = clamp(-d / 0.32, 0.0, 1.0);
    float film = swirl * 1.35 + (1.0 - facing) * 1.1 + (1.0 - bend) * 0.85 + uTime * 0.05;
    vec3 rainbow = 0.5 + 0.5 * cos(TAU * (film * uOpt.x + vec3(0.0, 0.33, 0.67)));
    vec3 c = mix(mix(uColA, uColB, pulse(film * 5.0)), rainbow, 0.48);
    float rim = pow(1.0 - bend, 2.2);
    c = warm(c, 0.34);
    over(c, body * clamp(cover * (0.30 + 0.45 * swirl) + rim * 0.46, 0.0, 0.90));
    shine(c, body * (rim * 0.36 + cover * 0.55 * swirl));
    vec2 u = p / s;
    vec2 a = u - vec2(0.24, 0.78);
    a = vec2(a.x * 0.80 + a.y * 0.60, a.y * 0.80 - a.x * 0.60);
    float spot = smoothstep(1.0, 0.25, length(a / vec2(0.105, 0.052)));
    vec2 b = u - vec2(0.80, 0.18);
    float dot0 = smoothstep(1.0, 0.2, length(b / 0.035));
    over(vec3(1.0), (spot * 0.88 + dot0 * 0.6) * body);
    shine(c, halo(abs(d), uLine.y) * uLine.z);
    over(c * 0.62, stroke(abs(d + uLine.x), uLine.x + px) * 0.4 * front);
    over(warm(c, 0.55), stroke(abs(d + uLine.x), uLine.x) * mix(0.5, 1.0, front));
}
