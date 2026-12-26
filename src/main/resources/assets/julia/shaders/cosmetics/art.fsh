#version 120
// left half of uArt: how much of each of the three colors, and coverage
// right half: glow, gloss and relief
uniform sampler2D uArt;
uniform vec3 uA;
uniform vec3 uB;
uniform vec3 uC;
uniform vec4 uGlow;
uniform vec4 uRim;
// gloss, iridescence, translucency, world light
uniform vec4 uSurface;
// mode, time, amount, scale
uniform vec4 uFx;
// opacity, soft edges
uniform vec2 uCover;
varying vec3 vNormal;
varying vec3 vView;
varying vec3 vLocal;
varying vec4 vColor;
varying vec2 vUv;

const vec3 KEY = vec3(0.3463, 0.7915, 0.5037);

float hash(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x), mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y);
}

float fbm(vec2 p) {
    float v = 0.0;
    float a = 0.5;
    for (int i = 0; i < 4; i++) {
        v += a * noise(p);
        p = p * 2.03 + vec2(17.1, 9.7);
        a *= 0.5;
    }
    return v;
}

vec3 spectrum(float t) {
    return 0.5 + 0.5 * cos(6.28318 * (t + vec3(0.0, 0.33, 0.67)));
}

vec4 cover(vec2 uv) {
    return texture2D(uArt, vec2(clamp(uv.x, 0.004, 0.996) * 0.5, clamp(uv.y, 0.002, 0.998)));
}

vec4 mask(vec2 uv) {
    return texture2D(uArt, vec2(clamp(uv.x, 0.004, 0.996) * 0.5 + 0.5, clamp(uv.y, 0.002, 0.998)));
}

float edge(float a) {
    if (uCover.y > 0.5) return a;
    float w = max(fwidth(a) * 0.75, 0.02);
    return smoothstep(0.5 - w, 0.5 + w, a);
}

vec3 paint(vec4 t) {
    return (uA * t.r + uB * t.g + uC * t.b) / max(t.r + t.g + t.b, 0.02) * min(1.0, (t.r + t.g + t.b) * 1.02);
}

float stars(vec2 p, float density, float time) {
    vec2 cell = floor(p);
    vec2 f = fract(p) - 0.5;
    float h = hash(cell);
    if (h > density) return 0.0;
    vec2 at = (vec2(hash(cell + 3.7), hash(cell + 8.1)) - 0.5) * 0.6;
    float d = length(f - at);
    float blink = 0.6 + 0.4 * sin(time * (1.5 + 3.0 * hash(cell + 1.3)) + 40.0 * h);
    return blink * (smoothstep(0.11, 0.0, d) + 0.35 * smoothstep(0.34, 0.0, d));
}

void main() {
    float mode = uFx.x;
    float time = uFx.y;
    vec2 uv = vUv;
    vec3 v = normalize(-vView);
    vec3 n = normalize(vNormal);
    if (dot(n, v) < 0.0) n = -n;

    if (mode > 0.5 && mode < 1.5) {
        float rise = uv.y * 2.2 - time * 1.35;
        float wave = fbm(vec2(uv.x * 2.6 + vColor.r * 13.0, rise)) - 0.47;
        uv.x += wave * uFx.z * (0.15 + uv.y) * 0.9;
    }

    vec4 t = cover(uv);
    vec4 m = mask(uv);
    float a = edge(t.a);
    vec3 base = paint(t) * (m.b * 2.0);
    if (mode < 0.5 || mode > 1.5) base *= vColor.rgb;
    float ndv = clamp(dot(n, v), 0.0, 1.0);
    float fres = pow(1.0 - ndv, 3.0);
    vec3 glow = uGlow.rgb * (uGlow.a * m.r);
    float light = uSurface.w;
    float gloss = uSurface.x * (0.25 + 0.75 * m.g);

    if (mode > 6.5 && mode < 7.5) {
        vec2 q = vLocal.xy * uFx.w * 3.0;
        float e = 0.12;
        float h0 = fbm(q + vec2(0.0, time * 0.22));
        float hx = fbm(q + vec2(e, time * 0.22));
        float hy = fbm(q + vec2(0.0, e + time * 0.22));
        n = normalize(n + vec3(h0 - hx, h0 - hy, 0.0) * uFx.z * 6.0);
        vec3 r = reflect(-v, n);
        float up = r.y;
        float band = smoothstep(-0.05, 0.05, up);
        vec3 ground = mix(uB * 0.12, uB * 0.85, smoothstep(-0.95, -0.02, up));
        vec3 sky = mix(vec3(1.0), uA * 0.62, smoothstep(0.02, 0.85, up));
        base = mix(ground, sky, band) + uC * smoothstep(0.86, 0.985, dot(r, KEY));
        base += spectrum(up * 0.7 + r.x * 0.5) * 0.10 * fres;
        gl_FragColor = vec4(min(base * light + glow, vec3(1.0)), a * vColor.a * uCover.x);
        if (gl_FragColor.a < 0.02) discard;
        return;
    }

    float key = max(dot(n, KEY), 0.0);
    float through = max(dot(-n, KEY), 0.0) * uSurface.z;
    float sky = 0.5 + 0.5 * n.y;
    vec3 lit = base * (0.60 + 0.16 * sky + 0.40 * key + 0.45 * through);
    vec3 halfway = normalize(KEY + v);
    float spec = pow(max(dot(n, halfway), 0.0), mix(14.0, 70.0, m.g)) * gloss;
    lit += vec3(spec) * (0.55 + 0.45 * base);
    if (uSurface.y > 0.0) {
        vec3 film = spectrum(ndv * 1.25 + uv.y * 0.55 + uv.x * 0.35 + time * 0.03);
        lit = mix(lit, lit * (0.55 + 0.9 * film) + film * (0.10 + 0.5 * fres + 0.35 * spec), uSurface.y * (0.35 + 0.65 * m.g));
    }
    lit += uRim.rgb * uRim.a * fres;
    vec3 col = lit * light;
    float opacity = uCover.x;

    if (mode > 0.5 && mode < 1.5) {
        float n1 = fbm(vec2(vUv.x * 3.0 + vColor.r * 17.0, vUv.y * 3.2 - time * 1.7));
        float heat = 1.12 - vUv.y * 1.02 + (n1 - 0.45) * 0.95 - abs(uv.x - 0.5) * 0.55;
        vec3 fire = mix(uB, uA, smoothstep(0.12, 0.55, heat));
        fire = mix(fire, uC, smoothstep(0.55, 1.05, heat));
        float eat = smoothstep(0.02, 0.24, heat);
        col = fire * (0.62 + 0.75 * n1) * (0.75 + 0.5 * m.b) * (0.55 + 0.45 * uGlow.a);
        a *= eat;
    } else if (mode > 1.5 && mode < 2.5) {
        vec2 q = vLocal.xy * uFx.w + v.xy * 0.55;
        float c1 = fbm(q * 1.5 + vec2(time * 0.020, -time * 0.013));
        float c2 = fbm(q * 2.3 + vec2(-time * 0.017, 6.3) + c1);
        vec3 space = uA * (0.16 + 0.35 * c1);
        space = mix(space, uB * 0.95, smoothstep(0.42, 0.86, c2) * 0.85);
        space += uC * pow(smoothstep(0.52, 0.92, c1 * c2 * 2.05), 2.0) * 0.55;
        float s = stars(vLocal.xy * uFx.w * 7.0 + v.xy * 0.9, 0.34, time);
        s += 0.75 * stars(vLocal.xy * uFx.w * 13.0 + v.xy * 2.1 + 5.0, 0.40, time * 1.3);
        s += 0.5 * stars(vLocal.xy * uFx.w * 23.0 + v.xy * 3.6 + 11.0, 0.5, time * 0.8);
        col = space * (0.75 + 0.45 * m.b) + vec3(0.95, 0.96, 1.0) * s * (0.75 + 0.25 * uGlow.a);
        col += uC * fres * 0.35;
    } else if (mode > 2.5 && mode < 3.5) {
        float lines = 0.5 + 0.5 * sin(vLocal.y * 190.0 * uFx.w - time * 9.0);
        float sweep = smoothstep(0.10, 0.0, abs(fract(vLocal.y * 0.55 - time * 0.22) - 0.5));
        float flick = 0.88 + 0.12 * step(0.12, hash(vec2(floor(time * 18.0), 3.0)));
        vec3 body = mix(uA, uB, smoothstep(-0.7, 0.8, vLocal.y));
        col = body * (0.24 + 0.30 * lines) + uC * m.r * 1.15 + uC * sweep * 0.45 + body * fres * 0.8;
        a *= (0.22 + 0.16 * lines + 0.80 * m.r + 0.22 * sweep + 0.35 * fres) * flick;
    } else if (mode > 3.5 && mode < 4.5) {
        float fold = sin(uv.x * 17.0 + sin(uv.y * 5.0 + time * 0.9) * 1.6 + time * 0.7);
        float shine = pow(max(0.0, 0.5 + 0.5 * sin(uv.y * 7.0 + fold * 1.1 - time * 1.4)), 5.0);
        col = base * (0.52 + 0.20 * sky + 0.34 * key + 0.12 * fold) * light;
        col += mix(uC, vec3(1.0), 0.35) * shine * (0.22 + 0.45 * gloss) * light + uC * fres * 0.25 * light;
    } else if (mode > 4.5 && mode < 5.5) {
        vec2 q = vec2(uv.x * 2.4, uv.y * 2.4) * uFx.w;
        float s1 = fbm(q + vec2(time * 0.10, -time * 0.34) + vColor.r * 9.0);
        float s2 = fbm(q * 1.9 + vec2(-time * 0.16, -time * 0.52) + s1 * 1.6);
        float body = smoothstep(0.18, 0.66, t.a * 0.92 + (s2 - 0.5) * uFx.z * 1.5);
        a = body * (0.55 + 0.6 * s1);
        col = mix(uA, uB, smoothstep(0.35, 0.75, s2)) * (0.45 + 0.75 * s1) * mix(light, 1.0, 0.35);
        float brink = body * (1.0 - body) * 4.0;
        col += uC * brink * 0.55 * uGlow.a;
    } else if (mode > 5.5 && mode < 6.5) {
        float at = uv.x * 0.8 + uv.y * 0.45;
        float cycle = fract(time / 4.4);
        float travel = smoothstep(0.55, 0.97, cycle);
        float bandPos = mix(-0.35, 1.6, travel);
        float shown = smoothstep(0.55, 0.64, cycle) * (1.0 - smoothstep(0.90, 0.99, cycle));
        float band = smoothstep(0.13, 0.09, abs(at - bandPos)) + 0.6 * smoothstep(0.05, 0.03, abs(at - bandPos - 0.21));
        vec3 r = reflect(-v, n);
        float horizon = smoothstep(-0.25, 0.55, r.y);
        vec3 glass = mix(uB, uA, smoothstep(0.05, 0.95, 1.0 - uv.y));
        vec3 film = spectrum(r.y * 0.45 + r.x * 0.28 + 0.12);
        col = glass * (0.55 + 0.55 * horizon) * mix(0.55, 1.0, light);
        col = mix(col, film * (0.45 + 0.75 * horizon), uSurface.y * 0.8);
        col += vec3(0.10) * horizon * uSurface.x + vec3(pow(max(dot(r, KEY), 0.0), 60.0)) * uSurface.x;
        col += uC * band * shown * uFx.z;
        a *= clamp(uCover.x + fres * 0.5 + band * shown * uFx.z * 0.5, 0.0, 1.0);
        opacity = 1.0;
    } else if (mode > 7.5 && mode < 8.5) {
        float flow = fbm(vec2(uv.x * 3.0, uv.y * 4.0 - time * 1.2) * uFx.w);
        float pulse = 0.72 + 0.28 * sin(time * 3.0 - uv.y * 7.0);
        col = mix(uB, uA, flow) * (0.35 + 0.85 * flow) + uC * m.r * pulse * 1.2;
        a *= clamp(0.30 + 0.5 * flow + m.r, 0.0, 1.0);
    } else if (mode > 8.5 && mode < 9.5) {
        float run = fract(m.g * 3.0 + uv.y * uFx.w - time * 0.42);
        float beam = pow(1.0 - run, 4.0) + 0.35 * pow(run, 9.0);
        glow *= 0.34 + uFx.z * 1.15 * beam;
    } else if (mode > 9.5) {
        float land = t.b / max(t.r + t.g + t.b, 0.02);
        float x = uv.x * 2.1;
        vec3 night = mix(vec3(0.015, 0.030, 0.085), vec3(0.045, 0.095, 0.190), uv.y);
        night += vec3(0.9, 0.95, 1.0) * (stars(uv * vec2(15.0, 24.0), 0.30, time) + 0.6 * stars(uv * vec2(27.0, 43.0) + 7.0, 0.36, time * 1.3)) * (1.0 - uv.y);
        vec3 veil = vec3(0.0);
        for (int i = 0; i < 2; i++) {
            float k = float(i);
            float bend = fbm(vec2(x * 1.15 + k * 5.0 + time * 0.050, time * 0.075 + k));
            float low = 0.36 + 0.20 * k + 0.34 * (bend - 0.45) + 0.05 * sin(x * 3.1 + time * 0.45 + k * 2.0);
            float h = low - uv.y;
            float ray = fbm(vec2(x * 8.5 + bend * 5.0 + k * 3.0, time * 0.32));
            float body = smoothstep(-0.015, 0.035, h) * exp(-max(h, 0.0) * (5.2 - 1.4 * k));
            veil += mix(uA, uB, smoothstep(0.03, 0.34, h)) * body * (0.45 + 1.25 * ray) * (1.0 - 0.28 * k);
        }
        col = night + veil * (0.75 + 0.35 * uGlow.a);
        col = mix(col, uC * (m.b * 2.0) * (0.75 + 0.5 * light) + (uA * 0.10 + uB * 0.05) * m.b, smoothstep(0.35, 0.65, land));
        glow = vec3(0.0);
    }

    col += glow;
    a *= vColor.a * opacity;
    if (a < 0.02) discard;
    gl_FragColor = vec4(min(col, vec3(1.0)), a);
}
