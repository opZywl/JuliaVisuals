void style() {
    vec3 v = vAt - uAim.xyz;
    float d2 = dot(v, v);
    float r2 = uOpt.x * uOpt.x;
    float near = exp(-d2 / r2) * uAim.w;
    float pool = exp(-d2 / (r2 * 0.30)) * uAim.w;
    vec3 c = mix(uColB, uColA, smoothstep(0.1, 0.8, near));
    over(c, (pool * 0.85 + near * 0.25) * cover * inner);
    shine(uColB, pool * cover * 0.55 * inner);
    shine(uColB, halo(edge, uLine.y) * uLine.z * near);
    over(uColB * 0.4, stroke(edge, uLine.x + 1.2 * px) * 0.45 * mix(uOpt.y, 1.0, near));
    over(c, stroke(edge, uLine.x * (0.62 + 0.55 * near)) * mix(uOpt.y, 1.0, near));
}
