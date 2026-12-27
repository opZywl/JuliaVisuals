float jag(float a, float k) {
    return noise(vec2(a * 5.0, k)) * 0.58 + noise(vec2(a * 13.0, k + 7.0)) * 0.28 + noise(vec2(a * 33.0, k + 19.0)) * 0.14 - 0.5;
}

void arc(float d, vec3 c, float power) {
    shine(c, halo(d, uLine.y) * uLine.z * power);
    over(uColB * 0.45, stroke(d, uLine.x * 1.5 + 0.8 * px) * power * 0.5);
    over(c, stroke(d, uLine.x) * power);
    over(warm(c, 0.88), stroke(d, uLine.x * 0.45) * power);
}

void style() {
    float rate = mix(11.0, 3.0, uFace.z);
    float t = uTime * rate;
    float step0 = floor(t);
    float f = smoothstep(0.55, 1.0, fract(t));
    float env = smoothstep(0.0, 0.16, corner);
    over(uColB, cover * inner);
    shine(uColB, halo(edge, uLine.y * 1.2) * uLine.z * 0.35);
    for (int i = 0; i < 3; i++) {
        float k = float(i);
        float seed = edgeId * 13.0 + k * 31.0;
        float off = mix(jag(along, seed + step0 * 3.7), jag(along, seed + (step0 + 1.0) * 3.7), f) * uOpt.x * env * (1.0 + k * 0.55);
        float on = k < 0.5 ? 0.85 + 0.15 * hash1(step0 + seed) : step(0.52, hash1(step0 * 1.7 + seed)) * 0.8;
        arc(abs(sd - off), mix(uColA, uColB, k * 0.4), on);
    }
    if (uOpt.y > 0.0) {
        float slow = floor(uTime * rate * 0.32);
        float face = dot(nor, vec3(5.0, 11.0, 17.0));
        float r = hash1(slow * 2.3 + face);
        float go = step(1.0 - uOpt.y, r) * inner * (1.0 - fract(uTime * rate * 0.32));
        vec2 u = p / s;
        if (hash1(slow + face * 1.7) > 0.5) u.x = 1.0 - u.x;
        float l = (u.x + u.y) * 0.5;
        float bolt = abs((u.x - u.y) * 0.7071 - jag(l * 1.6, slow * 5.1 + face + step0) * 0.55 * smoothstep(0.0, 0.15, min(l, 1.0 - l))) * min(s.x, s.y);
        arc(bolt, uColA, go);
    }
    vec2 c0 = p - step(s * 0.5, p) * s;
    float node = exp(-dot(c0, c0) * 900.0) * (0.6 + 0.4 * hash1(step0 + dot(bits, vec3(1.0, 2.0, 4.0))));
    shine(warm(uColA, 0.7), node * uState.x);
}
