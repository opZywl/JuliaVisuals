vec3 fire(float k) {
    vec3 c = mix(uColA * vec3(0.75, 0.35, 0.35), uColA, smoothstep(0.05, 0.35, k));
    c = mix(c, uColB, smoothstep(0.42, 0.92, k));
    return mix(c, vec3(1.0, 0.98, 0.90), smoothstep(0.90, 1.15, k) * 0.85);
}

float tongues(float a, float h, float tall, float seed) {
    float rise = uTime * 1.5;
    float bend = (noise(vec2(a * 3.0 + seed, h * 3.0 - rise * 0.8)) - 0.5) * 0.12 * smoothstep(0.0, tall, h);
    float f = fbm(vec2((a + bend) * 7.5 + seed, h * 4.6 - rise));
    float high = tall * (0.55 + 0.75 * noise(vec2(a * 2.4 + seed * 2.0, uTime * 0.55)));
    return clamp(1.12 - h / high + (f - 0.52) * 1.55, 0.0, 1.0) * smoothstep(-0.05, 0.02, h);
}

void style() {
    float tall = uOpt.x * uState.x;
    float k = 0.0;
    if (abs(nor.y) < 0.5) {
        float side = dot(nor, vec3(3.0, 0.0, 7.0));
        float in0 = smoothstep(-0.07, 0.04, min(p.x, s.x - p.x) + 0.05 * (noise(vec2(p.y * 6.0 - uTime * 2.0, side)) - 0.5));
        k = max(k, tongues(p.x, p.y - s.y, tall, side) * in0);
        k = max(k, tongues(p.x, p.y, tall * 0.62, side + 20.0) * in0 * front);
        float post = edge / (0.055 + 0.075 * noise(vec2(p.y * 5.0 - uTime * 2.4, side + bits.x * 5.0 + bits.z * 9.0)));
        k = max(k, clamp(1.05 - post, 0.0, 1.0) * step(-0.02, p.y) * step(p.y, s.y + 0.04) * step(0.5, axis) * step(axis, 1.5));
    } else {
        float ring = edge / (0.05 + 0.20 * tall * noise(p * 6.5 + vec2(0.0, uTime * 0.9)));
        k = clamp(1.05 - ring, 0.0, 1.0);
    }
    k *= 1.0 + hot * 0.4;
    float body = smoothstep(0.10, 0.62, k);
    over(uColA, cover * inner);
    shine(uColA, halo(edge, uLine.y) * uLine.z);
    over(fire(k), body * 0.88);
    glint(fire(k * 0.7), body * 0.16);
    over(fire(0.90), stroke(edge, uLine.x) * 0.9);
    if (abs(nor.y) < 0.5) {
        vec2 g = vec2(p.x * 7.0, (p.y - s.y) * 3.0 - uTime * 1.1);
        vec2 cell = floor(g);
        float r = hash2(cell + nor.xz * 13.0);
        vec2 q = fract(g) - 0.5 - vec2(0.3 * sin(uTime * 2.0 + r * 30.0), (r - 0.5) * 0.4);
        float h = p.y - s.y;
        float spark = exp(-dot(q * vec2(1.0, 2.2), q * vec2(1.0, 2.2)) * 90.0) * step(0.62, r) * smoothstep(tall * 1.9, tall * 0.4, h) * step(0.0, h) * step(0.0, p.x) * step(p.x, s.x);
        shine(fire(0.62), spark * uState.x);
    }
}
