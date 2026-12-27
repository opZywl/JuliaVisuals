void style() {
    vec3 look = normalize(uEye - vAt);
    float facing = min(abs(dot(look, nor)), 1.0);
    float rim = pow(1.0 - facing, 3.0);
    vec2 u = p / s;
    vec3 c = mix(uColB, uColA, clamp(u.y * 0.6 + u.x * 0.4, 0.0, 1.0));
    over(c, inner * (cover * (0.55 + 0.45 * u.y) + rim * 0.35 * smoothstep(0.0, 0.1, cover)));
    float lip = exp(-sq((edge - 0.045) / 0.022));
    over(uColA, lip * inner * 0.42);
    over(uColA, halo(edge, 0.16) * inner * 0.30);
    float x = (p.x + p.y) / (s.x + s.y);
    float at = fract(uTime * 0.13 + dot(nor, vec3(0.31, 0.0, 0.17))) * 1.9 - 0.45;
    float sheen = exp(-sq((x - at) / 0.085)) * 0.55 + exp(-sq((x - at - 0.15) / 0.022)) * 0.40;
    over(vec3(1.0), sheen * uOpt.x * inner);
    vec2 h = u - vec2(0.16, 0.86);
    over(vec3(1.0), smoothstep(0.012, 0.0, abs(h.x + h.y * 0.35) + max(abs(h.y) - 0.055, 0.0)) * inner * 0.6);
    shine(uColB, halo(edge, uLine.y) * uLine.z);
    over(uColB * 0.42, stroke(edge, uLine.x * 1.3 + 1.2 * px) * 0.5);
    over(uColA, stroke(edge, uLine.x) * 0.95);
}
