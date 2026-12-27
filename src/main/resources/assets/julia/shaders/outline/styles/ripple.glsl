void style() {
    float d = distance(vAt, uAim.xyz);
    float wave = pulse((d * uOpt.x - uTime * 0.95) * TAU);
    float crest = pow(wave, 6.0) * exp(-d * uOpt.y);
    vec3 c = mix(uColB, uColA, clamp(crest * 1.5, 0.0, 1.0));
    over(c, crest * cover * 1.7 * inner);
    shine(uColA, crest * cover * 0.9 * inner);
    shine(uColB, exp(-d * d * 60.0) * cover * inner);
    shine(c, halo(edge, uLine.y) * uLine.z * (0.40 + 0.90 * crest));
    over(uColB * 0.4, stroke(edge, uLine.x * 1.35) * 0.35);
    over(c, stroke(edge, uLine.x * (0.75 + 0.65 * crest)) * (0.72 + 0.28 * crest));
    over(warm(uColA, 0.75), stroke(edge, uLine.x * 0.5) * crest);
}
