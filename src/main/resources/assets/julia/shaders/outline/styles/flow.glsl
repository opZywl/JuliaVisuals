void style() {
    vec3 c = loop3(diag * 0.34 * uOpt.x - uTime * 0.24);
    over(c, cover * inner);
    shine(c, halo(edge, uLine.y) * uLine.z);
    over(c * 0.4, stroke(edge, uLine.x * 1.3) * 0.35);
    over(c, stroke(edge, uLine.x));
    float gleam = pow(pulse(diag * 2.1 - uTime * 2.6), 14.0);
    over(warm(c, 0.85), stroke(edge, uLine.x * 0.55) * gleam);
}
