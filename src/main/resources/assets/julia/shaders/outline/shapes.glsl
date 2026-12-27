mat2 turn(float a) {
    float c = cos(a);
    float n = sin(a);
    return mat2(c, -n, n, c);
}

float heart(vec2 q, float r) {
    q = vec2(abs(q.x), q.y + r * 0.62) / (r * 1.62);
    float d;
    if (q.y + q.x > 1.0) d = length(q - vec2(0.25, 0.75)) - 0.3536;
    else d = min(length(q - vec2(0.0, 1.0)), length(q - 0.5 * max(q.x + q.y, 0.0))) * sign(q.x - q.y);
    return d * r * 1.62;
}

float star(vec2 q, float r) {
    float a = atan(q.x, q.y);
    float k = TAU / 5.0;
    a = abs(mod(a + k * 0.5, k) - k * 0.5);
    vec2 v = length(q) * vec2(cos(a), sin(a));
    vec2 tip = vec2(r, 0.0);
    vec2 dent = 0.46 * r * vec2(cos(k * 0.5), sin(k * 0.5));
    vec2 e = dent - tip;
    vec2 w = v - tip;
    float t = clamp(dot(w, e) / dot(e, e), 0.0, 1.0);
    float side = e.x * w.y - e.y * w.x;
    return length(w - e * t) * (side > 0.0 ? -1.0 : 1.0);
}

float gem(vec2 q, float r) {
    q = abs(q);
    return (q.x * 0.86 + q.y * 0.62 - r * 0.66);
}

float petals(vec2 q, float r, float count) {
    float a = atan(q.y, q.x);
    float k = TAU / count;
    a = mod(a + k * 0.5, k) - k * 0.5;
    vec2 v = length(q) * vec2(cos(a), sin(a));
    vec2 e = (v - vec2(r * 0.56, 0.0)) / vec2(1.0, 0.80);
    float d = length(e) - r * 0.44;
    float notch = length(v - vec2(r * 1.10, 0.0)) - r * 0.17;
    return max(d, -notch);
}

float paw(vec2 q, float r) {
    float pad = length((q - vec2(0.0, -0.22 * r)) / vec2(1.12, 0.90)) - 0.46 * r;
    vec2 t = vec2(abs(q.x), q.y);
    float a = length((t - vec2(0.24 * r, 0.56 * r)) / vec2(0.82, 1.18)) - 0.22 * r;
    float b = length((t - vec2(0.66 * r, 0.20 * r)) / vec2(0.82, 1.10)) - 0.20 * r;
    return min(pad, min(a, b));
}

float leaf(vec2 q, float r) {
    q = abs(q);
    float w = 0.44 * r;
    float c = (r * r - w * w) / (2.0 * w);
    return length(q + vec2(0.0, c)) - (c + w);
}
