void style() {
    float reach = uOpt.x * 0.5 * len * (1.0 - uOpt.y * (0.5 - 0.5 * cos(uTime * 1.9)));
    float d = length(vec2(max(corner - reach, 0.0), edge));
    over(uColB, cover * inner);
    shine(uColB, halo(d, uLine.y) * uLine.z);
    over(uColB * 0.30, stroke(d, uLine.x + 1.8 * px) * 0.6 * mine);
    over(uColA, stroke(d, uLine.x) * mine);
}
