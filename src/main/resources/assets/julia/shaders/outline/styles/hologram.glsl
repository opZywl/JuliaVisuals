void style() {
    float calm = 1.0 - uFace.z;
    float beat = floor(uTime * 9.0);
    float strip = floor((vAt.y + vAt.x * 0.37 + vAt.z * 0.21) * 11.0);
    float slip = step(0.955, hash1(strip + beat * 1.7)) * uOpt.y * calm * (hash1(strip * 3.0 + beat) - 0.5) * 0.16;
    float d = abs(sd + slip * step(axis, 1.5) * step(0.5, axis));
    float h = vAt.y / uSize.y;
    float scan = pulse(vAt.y * uOpt.x * TAU - uTime * 5.0);
    if (abs(nor.y) > 0.5) scan = pulse(vAt.z * uOpt.x * TAU - uTime * 5.0);
    float sweep = exp(-sq((fract(h * 0.5 - uTime * 0.23 + 0.25) - 0.5) * 9.0));
    vec2 g = abs(fract(p * 4.0 + 0.5) - 0.5) / 4.0;
    float grid = clamp(1.0 - min(g.x, g.y) / px * 0.8, 0.0, 1.0);
    float live = 1.0 - 0.16 * calm * step(0.80, hash1(beat));
    vec3 c = mix(uColB, uColA, clamp(h, 0.0, 1.0));
    over(uColB, cover * inner * 0.55);
    shine(c, inner * cover * (0.22 + 0.55 * scan * scan + 0.35 * grid + 0.95 * sweep) * live);
    shine(uColB, halo(d, uLine.y) * uLine.z * live);
    float split = uOpt.y * 0.010;
    shine(vec3(uColA.r, 0.0, uColA.b) * 0.6, stroke(abs(sd + slip + split), uLine.x) * 0.5 * live);
    over(uColA, stroke(d, uLine.x) * live);
    over(warm(uColA, 0.75), stroke(d, uLine.x * 0.45) * live * (0.6 + 0.4 * sweep));
}
