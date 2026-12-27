void style() {
    over(uColB, cover * inner);
    shine(uColA, halo(edge, uLine.y) * uLine.z);
    over(vec3(0.0), stroke(edge, uLine.x + 1.2 * px) * 0.6 * uOpt.x);
    over(uColA, stroke(edge, uLine.x));
}
