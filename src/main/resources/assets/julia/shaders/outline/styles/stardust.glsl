void style() {
    vec3 c = mix(uColA, uColB, pulse(diag * 1.5 - uTime * 0.5));
    over(uColB, cover * inner);
    shine(uColB, halo(edge, uLine.y * 0.7) * uLine.z * 0.45);
    over(uColB * 0.45, stroke(edge, uLine.x + 1.2 * px) * 0.4);
    over(c, stroke(edge, uLine.x) * 0.85);
    for (int i = 0; i < 4; i++) {
        float f = float(i);
        float n = uOpt.x * (1.0 + f * 0.31);
        float place = along * n + f * 0.37;
        float id = floor(place) + edgeId * 19.0 + f * 131.0;
        float a = hash1(id);
        float b = hash1(id + 7.3);
        float life = fract(uTime * (0.16 + 0.24 * a) + b);
        float round = floor(uTime * (0.16 + 0.24 * a) + b);
        float shift = hash1(id + round * 3.1);
        vec2 q = vec2((fract(place) - 0.5 - (shift - 0.5) * 0.5) / n + past, across - mix(0.0, uLine.y * (shift * 1.7 - 0.7), sqrt(life)));
        float size = uOpt.y * (0.45 + 0.75 * b) * sin(life * 3.14159);
        float light = sparkle(q, size) * grown * mine * (0.75 + 0.25 * sin(uTime * 9.0 * (1.0 - uFace.z) + a * TAU));
        over(uColB * 0.7, smoothstep(0.10, 0.55, light) * 0.55);
        glint(mix(c, vec3(1.0), 0.45), light);
        ink.a = max(ink.a, min(light, 1.0) * 0.6);
    }
}
