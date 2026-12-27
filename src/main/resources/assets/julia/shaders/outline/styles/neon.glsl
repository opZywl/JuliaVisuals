void style() {
    float flow = pulse(diag * 1.9 - uTime * 1.1);
    vec3 tube = mix(uColA, uColB, flow);
    float buzz = uOpt.x * (1.0 - uFace.z) * step(0.86, noise(vec2(uTime * 9.0, edgeId * 7.7 + uSeed)));
    float on = (0.92 + 0.08 * sin(uTime * 2.3)) * (1.0 - 0.72 * buzz);
    over(tube, cover * inner * (0.35 + 0.65 * halo(edge, 0.55)));
    over(tube * 0.55, halo(edge, uLine.y * 0.55) * 0.34 * inner * on);
    shine(tube, halo(edge, uLine.y) * uLine.z * on);
    over(tube * 0.30, stroke(edge, uLine.x * 1.45) * 0.42);
    over(tube, stroke(edge, uLine.x) * mix(1.0, 0.55, buzz));
    over(warm(tube, 0.84), stroke(edge, uLine.x * 0.48) * on);
}
