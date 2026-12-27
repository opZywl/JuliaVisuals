float melt(float a, float b, float k) {
    float h = clamp(0.5 + 0.5 * (b - a) / k, 0.0, 1.0);
    return mix(b, a, h) - k * h * (1.0 - h);
}

void style() {
    float wet = -1.0;
    float d = 1.0;
    float shade = 0.0;
    if (nor.y > 0.5) {
        d = -edge * inside + edge * (1.0 - inside);
        shade = 1.0;
    } else if (abs(nor.y) < 0.5) {
        float n = 7.0;
        float down = s.y - p.y;
        float at = p.x * n;
        float id = floor(at);
        float side = dot(nor, vec3(3.0, 0.0, 7.0));
        d = down - 0.075 - 0.018 * sin(p.x * 11.0 + side + uTime * 0.7);
        for (int i = -1; i <= 1; i++) {
            float k = id + float(i);
            float h = hash2(vec2(k, side + 3.0));
            float g = hash2(vec2(k, side + 8.0));
            float slow = 0.80 + 0.20 * sin(uTime * (0.5 + 0.6 * g) + h * 20.0);
            float tall = uOpt.x * s.y * (0.16 + 0.84 * h * h) * slow * uState.x;
            float r = (0.30 + 0.15 * g) / n;
            float x = (at - k - 0.5 - (g - 0.5) * 0.25) / n;
            vec2 q = vec2(x, down - clamp(down, 0.0, tall));
            float bulge = r * (0.80 + 0.32 * smoothstep(tall - 0.12, tall, down));
            d = melt(d, length(q) - bulge, 0.045);
        }
        d = max(d, -down);
        d = max(d, max(-p.x, p.x - s.x));
    }
    float mask = cut(d) * front * uState.x * smoothstep(0.0, 0.05, cover);
    float deep = clamp(-d / 0.075, 0.0, 1.0);
    vec3 c = mix(uColA * 0.62, uColA, smoothstep(0.0, 0.65, deep));
    if (shade < 0.5) {
        vec2 slope = vec2(dFdx(d), dFdy(d));
        float lit = clamp((slope.x - slope.y) / max(length(slope), 0.00001) * -0.7071, 0.0, 1.0);
        c = mix(c, uColB, lit * (1.0 - deep) * 0.85);
        c = mix(c, uColB, smoothstep(0.35, 0.55, deep) * smoothstep(0.85, 0.6, deep) * 0.20);
    } else {
        float ring = exp(-sq((edge - 0.085) / 0.028));
        float wave = pulse(p.x * 7.0 + p.y * 5.0 + uTime * 0.8);
        c = mix(c, uColB, ring * (0.35 + 0.45 * wave));
        c = mix(uColA, c, smoothstep(0.35, 0.0, edge));
    }
    over(vec3(0.0), cut(d - 0.022) * 0.22 * front * inside * uState.x * smoothstep(0.0, 0.05, cover));
    over(c, mask * mix(cover, 1.0, smoothstep(0.35, 0.0, deep) * 0.5));
    shine(uColA, halo(edge, uLine.y) * uLine.z);
    over(mix(uColA, uColB, 0.35), stroke(edge, uLine.x));
}
