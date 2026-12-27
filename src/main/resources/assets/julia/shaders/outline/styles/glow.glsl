void style() {
    float breath = 1.0 - uOpt.x * pulse(uTime * 1.7 - diag * 1.1);
    vec3 c = mix(uColA, uColB, pulse(diag * 1.4 - uTime * 0.8));
    float far = halo(edge, uLine.y);
    over(c, (far * 0.46 + cover) * inner * breath);
    shine(c, far * uLine.z * breath);
    shine(warm(c, 0.65), halo(edge, uLine.y * 0.24) * uLine.z * 0.95 * breath);
    over(warm(c, 0.4), stroke(edge, uLine.x) * 0.5);
}
