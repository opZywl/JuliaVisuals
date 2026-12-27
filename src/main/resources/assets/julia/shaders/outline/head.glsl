#version 120
varying vec3 vAt;
varying vec3 vNormal;
varying vec3 vShare;

uniform vec3 uSize;
uniform vec3 uEye;
uniform vec3 uColA;
uniform vec3 uColB;
uniform vec3 uColC;
uniform vec4 uLine;
uniform vec4 uFace;
uniform vec4 uState;
uniform vec4 uAim;
uniform vec3 uAimSide;
uniform vec4 uOpt;
uniform float uTime;
uniform float uSeed;

const float TAU = 6.2831853;

vec4 ink = vec4(0.0);
vec3 nor;
vec2 p;
vec2 s;
vec2 foot;
vec2 run;
vec3 bits;
float edge;
float sd;
float across;
float past;
float front;
float mine;
float mineAt;
float inside;
float inner;
float along;
float len;
float corner;
float diag;
float axis;
float edgeId;
float px;
float grown;
float cover;
float hot;

float sq(float x) {
    return x * x;
}

float hash1(float n) {
    return fract(sin(n * 78.233 + uSeed * 0.37) * 43758.5453);
}

float hash2(vec2 v) {
    return fract(sin(dot(v, vec2(127.1, 311.7))) * 43758.5453);
}

float noise(vec2 v) {
    vec2 i = floor(v);
    vec2 f = fract(v);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash2(i), hash2(i + vec2(1.0, 0.0)), f.x), mix(hash2(i + vec2(0.0, 1.0)), hash2(i + vec2(1.0, 1.0)), f.x), f.y);
}

float fbm(vec2 v) {
    return noise(v) * 0.54 + noise(v * 2.03 + 17.0) * 0.29 + noise(v * 4.11 + 41.0) * 0.17;
}

void over(vec3 c, float a) {
    a = clamp(a, 0.0, 1.0);
    ink = vec4(mix(ink.rgb, c, a), ink.a + (1.0 - ink.a) * a);
}

void glint(vec3 c, float a) {
    ink.rgb += c * max(a, 0.0);
}

void shine(vec3 c, float a) {
    a = max(a, 0.0);
    float soak = min(a, 1.0) * 0.64;
    ink.rgb = ink.rgb * (1.0 - soak * 0.35) + c * a;
    ink.a += (1.0 - ink.a) * soak;
}

float cut(float d) {
    return clamp(0.5 - d / px, 0.0, 1.0);
}

float stroke(float d, float w) {
    float least = 0.62 * px;
    float thick = max(w, least);
    return clamp((thick - d) / px + 0.5, 0.0, 1.0) * clamp(w / least, 0.42, 1.0) * grown;
}

float halo(float d, float r) {
    float k = clamp(1.0 - max(d, 0.0) / max(r, 0.0001), 0.0, 1.0);
    float k2 = k * k;
    return (0.62 * k2 * k2 * k + 0.38 * k2) * grown;
}

float pulse(float x) {
    return 0.5 + 0.5 * sin(x);
}

vec3 warm(vec3 c, float white) {
    return mix(c, vec3(1.0), white);
}

vec3 loop3(float t) {
    t = fract(t) * 3.0;
    float f = smoothstep(0.0, 1.0, fract(t));
    if (t < 1.0) return mix(uColA, uColB, f);
    if (t < 2.0) return mix(uColB, uColC, f);
    return mix(uColC, uColA, f);
}

float sparkle(vec2 q, float size) {
    vec2 a = abs(q) / max(size, 0.0001);
    float core = exp(-dot(a, a) * 22.0);
    float rays = exp(-a.x * 26.0 - a.y * 4.2) + exp(-a.y * 26.0 - a.x * 4.2);
    return core + rays * 0.75;
}

vec2 upright(vec2 q) {
    if (abs(nor.y) < 0.5) return q;
    vec2 away = uSize.xz * 0.5 - uEye.xz;
    vec2 up = abs(away.x) > abs(away.y) ? vec2(sign(away.x), 0.0) : vec2(0.0, sign(away.y));
    return vec2(dot(q, vec2(-up.y, up.x)), dot(q, up));
}

float lap() {
    float low = 1.0 - bits.y;
    float f = clamp(along / len, 0.0, 1.0);
    if (axis < 0.5) return (bits.z < 0.5 ? f : 3.0 - f) + low;
    if (axis > 1.5) return (bits.x > 0.5 ? 1.0 + f : 4.0 - f) + low;
    return (bits.z < 0.5 ? bits.x : 3.0 - bits.x) + 1.0 - f;
}

void place() {
    nor = floor(vNormal + 0.5);
    front = step(0.5, vShare.x);
    mine = vShare.y;
    mineAt = vShare.z;
    vec3 n = abs(nor);
    if (n.y > 0.5) {
        p = vAt.xz;
        s = uSize.xz;
    } else if (n.x > 0.5) {
        p = vAt.zy;
        s = uSize.zy;
    } else {
        p = vAt.xy;
        s = uSize.xy;
    }
    vec2 fw = max(fwidth(p), vec2(0.00001));
    vec2 m = min(p, s - p);
    vec2 o = max(-m, vec2(0.0));
    inside = step(0.0, min(m.x, m.y));
    bool byX = inside > 0.5 ? m.x < m.y : o.x > o.y;
    edge = inside > 0.5 ? min(m.x, m.y) : length(o);
    sd = inside > 0.5 ? -edge : edge;
    vec2 c = clamp(p, vec2(0.0), s);
    if (byX) {
        foot = vec2(p.x < s.x * 0.5 ? 0.0 : s.x, c.y);
        along = c.y;
        len = s.y;
        run = vec2(0.0, 1.0);
    } else {
        foot = vec2(c.x, p.y < s.y * 0.5 ? 0.0 : s.y);
        along = c.x;
        len = s.x;
        run = vec2(1.0, 0.0);
    }
    vec2 beyond = max(-p, p - s);
    across = byX ? beyond.x : beyond.y;
    past = dot(p, run) - along;
    vec2 dir = edge > 0.0001 ? (p - foot) / edge : run.yx;
    px = min(length(fw * dir), 0.35);
    corner = min(along, len - along);
    vec3 at;
    if (n.y > 0.5) {
        at = vec3(foot.x, nor.y > 0.0 ? uSize.y : 0.0, foot.y);
        axis = byX ? 2.0 : 0.0;
    } else if (n.x > 0.5) {
        at = vec3(nor.x > 0.0 ? uSize.x : 0.0, foot.y, foot.x);
        axis = byX ? 1.0 : 2.0;
    } else {
        at = vec3(foot.x, foot.y, nor.z > 0.0 ? uSize.z : 0.0);
        axis = byX ? 1.0 : 0.0;
    }
    bits = step(uSize * 0.5, at);
    diag = at.x + at.y + at.z;
    edgeId = axis * 4.0 + (axis < 0.5 ? bits.y + bits.z * 2.0 : axis < 1.5 ? bits.x + bits.z * 2.0 : bits.x + bits.y * 2.0);
    grown = smoothstep(0.0, 0.14, uState.x * (0.5 * len + 0.14) - corner);
    float only = uFace.y > 0.5 ? step(0.5, dot(nor, uAimSide)) : 1.0;
    inner = inside * front * only * uState.x;
    cover = uFace.x;
    hot = uState.z > 2.5 ? uState.y : 0.0;
}
